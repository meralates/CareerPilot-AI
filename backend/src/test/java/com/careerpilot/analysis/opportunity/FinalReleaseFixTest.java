package com.careerpilot.analysis.opportunity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.IntegrationTest;
import com.careerpilot.ai.OpenRouterClient;
import com.careerpilot.ai.dto.AiCompletionResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Final release: sürüm duyarlı önbellek, geçmişin korunması, avantaj bağlamı ve fırsat tekilleştirme (mock AI). */
@IntegrationTest
class FinalReleaseFixTest {

    private static final String JOB = "Globex Labs is hiring a Backend Engineer in Berlin. You will build services and APIs "
            + "with the team and keep the platform healthy and reliable for customers.\nQualifications\nJava is required.\n"
            + "What we offer\nOpportunity to get company paid Professional Certificates (Google Cloud Platform, Confluent Kafka, etc)\n";

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired EntityManager entityManager;
    @MockitoBean OpenRouterClient openRouterClient;

    @Test
    void anAnalysisFromEarlierRulesIsNotACacheHitAndIsKeptInHistory() throws Exception {
        String token = user("old");
        aiReturns(req("Java", "MET"));
        long jobId = analyze(token, JOB).get("job").get("id").asLong();

        // Simulate a row written by the previous release: other cache key, older prompt, no rules version.
        entityManager.flush();
        entityManager.createNativeQuery("update job_analysis set cache_key = :k, prompt_version = 'v2' where job_posting_id = :j")
                .setParameter("k", "a".repeat(64)).setParameter("j", jobId).executeUpdate();
        entityManager.createNativeQuery("update opportunity_analysis set rules_version = null, prompt_version = 'v2' "
                + "where job_posting_id = :j").setParameter("j", jobId).executeUpdate();
        entityManager.clear();

        JsonNode fresh = analyze(token, JOB); // one click, no force

        assertThat(fresh.get("meta").get("cached").asBoolean()).isFalse();
        assertThat(fresh.get("meta").get("rulesOutdated").asBoolean()).isFalse();
        assertThat(fresh.get("job").get("id").asLong()).isEqualTo(jobId);
        verify(openRouterClient, times(2)).complete(any());
        mockMvc.perform(as(token, get("/api/analysis/history"))).andExpect(jsonPath("$", hasSize(2)));
        mockMvc.perform(as(token, get("/api/dashboard")))
                .andExpect(jsonPath("$.recentAnalyses", hasSize(1)))
                .andExpect(jsonPath("$.recentAnalyses[0].earlierVersions").value(1));

        assertThat(analyze(token, JOB).get("meta").get("cached").asBoolean()).isTrue(); // current result is reused
        verify(openRouterClient, times(2)).complete(any());
    }

    @Test
    void portfolioAndProfileSummaryChangesInvalidateTheCache() throws Exception {
        String token = user("inv");
        aiReturns(req("Java", "MET"));
        analyze(token, JOB);

        mockMvc.perform(as(token, post("/api/projects")).content(
                "{\"name\":\"Ledger\",\"description\":\"A bookkeeping service\",\"status\":\"COMPLETED\"}"))
                .andExpect(status().isCreated());
        analyze(token, JOB);
        verify(openRouterClient, times(2)).complete(any());
        analyze(token, JOB);
        verify(openRouterClient, times(2)).complete(any());
    }

    @Test
    void certificationOffersAreNeverRequirementsOrGaps() throws Exception {
        String token = user("ben");
        aiReturns(req("Java", "MET") + "," + req("Kafka", "MISSING") + "," + req("Google Cloud Platform", "MISSING"));

        mockMvc.perform(as(token, post("/api/opportunities/analyze")).content(input(JOB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compatibility.requirements[*].name", hasItem("Java")))
                .andExpect(jsonPath("$.compatibility.requirements[*].name", not(hasItem("Kafka"))))
                .andExpect(jsonPath("$.compatibility.requirements[*].name", not(hasItem("Google Cloud Platform"))))
                .andExpect(jsonPath("$.compatibility.requirements[*].name", not(hasItem("GCP"))))
                .andExpect(jsonPath("$.compatibility.technicalScore").value(100.0));
    }

    @Test
    void theSameOpportunityPastedTwiceIsListedAndCountedOnce() throws Exception {
        String token = user("dup");
        aiReturns(req("Java", "MET"));
        long first = analyze(token, JOB).get("job").get("id").asLong();
        long second = analyze(token, JOB + "Apply today.").get("job").get("id").asLong();
        assertThat(second).isNotEqualTo(first);

        mockMvc.perform(as(token, get("/api/dashboard")))
                .andExpect(jsonPath("$.recentAnalyses", hasSize(1)))
                .andExpect(jsonPath("$.recentAnalyses[0].jobPostingId").value((int) second));
        mockMvc.perform(as(token, get("/api/analysis/history"))).andExpect(jsonPath("$", hasSize(2)));
        mockMvc.perform(as(token, get("/api/insights/recommendations")))
                .andExpect(jsonPath("$.scope.currentAnalyses").value(1))
                .andExpect(jsonPath("$.scope.duplicatesIgnored").value(1));
    }

    private void aiReturns(String requirements) {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(
                "{\"job\":{\"company\":\"Globex Labs\",\"jobTitle\":\"Backend Engineer\",\"location\":\"Berlin\"},\"requirements\":["
                        + requirements + "],\"assessment\":\"A short assessment.\",\"cvStrategy\":{\"recommendation\":\"Lead with "
                        + "backend work.\"},\"projects\":[],\"nextActions\":[]}", 1, 1, "test-model"));
    }

    private static String req(String name, String match) {
        return ("{\"category\":\"SKILL\",\"name\":\"%s\",\"description\":\"d\",\"importance\":\"MANDATORY\",\"minimumLevel\":null,"
                + "\"sourceEvidence\":\"%s\",\"matchStatus\":\"%s\",\"userEvidence\":null,\"alternativeGroup\":null}")
                .formatted(name, name, match);
    }

    private JsonNode analyze(String token, String text) throws Exception {
        return objectMapper.readTree(mockMvc.perform(as(token, post("/api/opportunities/analyze")).content(input(text)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private String input(String value) throws Exception {
        return "{\"input\":" + objectMapper.writeValueAsString(value) + ",\"force\":false}";
    }

    private String user(String tag) throws Exception {
        String res = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"U\",\"lastName\":\"T\",\"email\":\"%s-final@example.test\",\"password\":\"Passw0rdOk\"}".formatted(tag)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(res).get("token").asText();
        mockMvc.perform(as(token, post("/api/resumes/manual"))
                .content("{\"type\":\"MASTER\",\"extractedText\":\"Backend developer. Built Java services.\"}"))
                .andExpect(status().isCreated());
        return token;
    }

    private static MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder b) {
        return b.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }
}
