package com.careerpilot.analysis.opportunity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.IntegrationTest;
import com.careerpilot.ai.OpenRouterClient;
import com.careerpilot.ai.dto.AiCompletionRequest;
import com.careerpilot.ai.dto.AiCompletionResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Son kabul düzeltmeleri: deneyim aralığı, kanıt, ortak analiz kapsamı, AI tercihleri ve parola (mock AI). */
@IntegrationTest
class FinalAcceptanceTest {

    private static final String INTRO = "Globex Labs is hiring a Backend Engineer in Berlin. You will build services and "
            + "APIs with the team and keep the platform healthy and reliable for customers.\nQualifications\nJava is required.\n";

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @MockitoBean OpenRouterClient openRouterClient;

    @Test
    void aNewGraduateIsEligibleForAZeroToThreeYearRange() throws Exception {
        String token = user("grad");
        aiReturns(job(req("SKILL", "Java", "MET") + "," + experience("0-3 years of experience", "MISSING")), "");

        JsonNode result = analyze(token, INTRO + "0-3 years of experience.");

        assertThat(result.at("/compatibility/experienceEligibility").asText()).isEqualTo("MET");
        assertThat(result.at("/decision/recommendation").asText()).isEqualTo("STRONG_MATCH");
        assertThat(result.at("/decision/mandatory/missing").asInt()).isZero();
        assertThat(result.at("/decision/concerns").toString()).doesNotContain("years");
    }

    @Test
    void sevenPlusMandatoryYearsIsMissingAndLowPriority() throws Exception {
        String token = user("seven");
        aiReturns(job(req("SKILL", "Java", "MET") + "," + experience("7+ years of experience", "MET")), "");

        JsonNode result = analyze(token, INTRO + "7+ years of experience is required.");

        assertThat(result.at("/compatibility/experienceEligibility").asText()).isEqualTo("MISSING");
        assertThat(result.at("/decision/recommendation").asText()).isEqualTo("LOW_PRIORITY");
    }

    @Test
    void metSkillsAreNotLearningGoalsAndProjectTagsComeFromThePortfolio() throws Exception {
        String token = user("port");
        mockMvc.perform(as(token, post("/api/projects")).content("{\"name\":\"Ledger\",\"status\":\"COMPLETED\","
                + "\"techStack\":\"CSS, Java, PostgreSQL\",\"responsibilities\":\"Built bookkeeping endpoints\"}"))
                .andExpect(status().isCreated());
        aiReturns(job(req("SKILL", "Java", "MET") + "," + req("SKILL", "JavaScript", "MISSING")),
                "\"projects\":[{\"name\":\"Ledger\",\"relevance\":\"Uses Kafka streams\",\"technologies\":[\"CSS\",\"Kafka\",\"JavaScript\"],"
                        + "\"contributionsToEmphasize\":[\"Built bookkeeping endpoints\"]}],"
                        + "\"nextActions\":[{\"priority\":\"HIGH\",\"type\":\"ADD_LEARNING_GOAL\",\"text\":\"Learn Java\",\"skill\":\"Java\"}]");

        JsonNode result = analyze(token, INTRO + "JavaScript is required.");

        assertThat(result.at("/projects/0/technologies").toString()).isEqualTo("[\"Java\",\"CSS\"]");
        assertThat(result.at("/projects/0/relevance").isNull()).isTrue();
        assertThat(result.at("/nextActions").toString()).doesNotContain("Learn Java");
    }

    @Test
    void projectKnowledgeIsNeverTurnedIntoProfessionalExperience() throws Exception {
        String token = user("claim");
        aiReturns(job(req("SKILL", "Java", "MET")), "\"cvStrategy\":{\"recommendation\":\"Lead with backend work.\","
                + "\"wordingExamples\":[{\"current\":\"Built Java services.\",\"suggested\":\"Professional experience building Java services.\"},"
                + "{\"current\":\"Built Java services.\",\"suggested\":\"Led the team that built Java services.\"},"
                + "{\"current\":\"Built Java services.\",\"suggested\":\"Java services built by me.\"}]}");

        JsonNode result = analyze(token, INTRO);

        assertThat(result.at("/cvStrategy/wordingExamples")).hasSize(1);
        assertThat(result.at("/cvStrategy/wordingExamples/0/suggested").asText()).isEqualTo("Java services built by me.");
    }

    @Test
    void unsavedAnalysesFeedInsightsAndReportsOncePerOpportunity() throws Exception {
        String token = user("scope");
        aiReturns(job(req("SKILL", "Java", "MET") + "," + req("SKILL", "Docker", "MISSING")), "");
        analyze(token, INTRO + "Docker is required.");
        analyze(token, INTRO + "Docker is required. Apply today."); // same opportunity, slightly different text

        mockMvc.perform(as(token, get("/api/insights/skill-gap")))
                .andExpect(jsonPath("$.coverage.totalJobs").value(0))
                .andExpect(jsonPath("$.coverage.analyzedJobs").value(1))
                .andExpect(jsonPath("$.coverage.unsavedAnalyzedJobs").value(1))
                .andExpect(jsonPath("$.skills[?(@.name=='Docker')].occurrenceCount").value(1));
        mockMvc.perform(as(token, get("/api/analysis/history")))
                .andExpect(jsonPath("$", hasSize(2))).andExpect(jsonPath("$[0].saved").value(false));
        mockMvc.perform(as(token, get("/api/bulk-job-analysis/candidates")))
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].saved").value(false));

        report("{\"title\":\"Docker\",\"detail\":\"d\",\"evidence\":\"e\"},{\"title\":\"Java\",\"detail\":\"d\",\"evidence\":\"e\"}");
        mockMvc.perform(as(token, post("/api/reports")))
                .andExpect(jsonPath("$.snapshot.analyzedJobs").value(1))
                .andExpect(jsonPath("$.report.learningPriorities", hasSize(1))) // the met skill is not proposed
                .andExpect(jsonPath("$.report.learningPriorities[0].basis").value("JOB_DEMAND"));
        mockMvc.perform(as(token, get("/api/applications"))).andExpect(jsonPath("$", hasSize(0)));

        // A profile change marks the analyses for re-analysis; nothing is deleted.
        mockMvc.perform(as(token, post("/api/skills")).content("{\"name\":\"Go\",\"currentLevel\":1,\"resources\":[]}"))
                .andExpect(status().isCreated());
        mockMvc.perform(as(token, get("/api/insights/skill-gap")))
                .andExpect(jsonPath("$.coverage.analyzedJobs").value(0)).andExpect(jsonPath("$.coverage.outdatedJobs").value(1));
        mockMvc.perform(as(token, get("/api/analysis/history")))
                .andExpect(jsonPath("$", hasSize(2))).andExpect(jsonPath("$[0].outdated").value(true));
    }

    @Test
    void aFinishedInternshipIsNotTheCurrentPosition() throws Exception {
        String token = user("pos");
        mockMvc.perform(as(token, post("/api/work-experience")).content("{\"title\":\"Backend Developer Intern\",\"company\":\"Initech\","
                + "\"employmentType\":\"INTERNSHIP\",\"startDate\":\"2025-06-01\",\"endDate\":\"2025-09-01\",\"current\":false}"))
                .andExpect(status().isCreated());
        mockMvc.perform(as(token, post("/api/skills")).content("{\"name\":\"Java\",\"currentLevel\":3,\"resources\":[]}"));
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(
                "{\"currentCareerPosition\":{\"title\":\"Backend Developer Intern\",\"detail\":\"d\",\"evidence\":\"e\"},"
                        + "\"strengths\":[{\"title\":\"Java\",\"detail\":\"d\",\"evidence\":\"e\"}]}", 1, 1, "m"));

        mockMvc.perform(as(token, post("/api/reports")))
                .andExpect(jsonPath("$.report.currentCareerPosition.title").value("Job seeker"));
    }

    @Test
    void languagePreferenceIsPerUserAppliedToPromptsAndPartOfTheCacheKey() throws Exception {
        String turkish = user("tr");
        String other = user("en");
        aiReturns(job(req("SKILL", "Java", "MET")), "");
        analyze(turkish, INTRO);

        mockMvc.perform(as(turkish, put("/api/settings/ai")).content("{\"analysisLanguage\":\"TURKISH\",\"analysisDetail\":\"DETAILED\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(as(other, get("/api/settings/ai")))
                .andExpect(jsonPath("$.analysisLanguage").value("ENGLISH")).andExpect(jsonPath("$.analysisDetail").value("CONCISE"));

        assertThat(analyze(turkish, INTRO).at("/meta/cached").asBoolean()).isFalse();
        assertThat(analyze(turkish, INTRO).at("/meta/cached").asBoolean()).isTrue();
        ArgumentCaptor<AiCompletionRequest> sent = ArgumentCaptor.forClass(AiCompletionRequest.class);
        verify(openRouterClient, times(2)).complete(sent.capture());
        assertThat(sent.getAllValues().get(0).systemPrompt()).contains("OUTPUT LANGUAGE: English");
        assertThat(sent.getAllValues().get(1).systemPrompt()).contains("OUTPUT LANGUAGE: Turkish")
                .contains("language of the candidate's existing CV");

        // switching back reuses the English result and does not mark anything outdated
        mockMvc.perform(as(turkish, put("/api/settings/ai")).content("{\"analysisLanguage\":\"ENGLISH\",\"analysisDetail\":\"CONCISE\"}"));
        JsonNode english = analyze(turkish, INTRO);
        assertThat(english.at("/meta/cached").asBoolean()).isTrue();
        assertThat(english.at("/meta/outdated").asBoolean()).isFalse();
        verify(openRouterClient, atLeastOnce()).complete(any());
    }

    @Test
    void changingThePasswordNeedsTheCurrentOneAndEndsOtherSessions() throws Exception {
        String token = user("pwd");
        mockMvc.perform(as(token, put("/api/settings/password")).content(passwords("Wrong1234", "NewPassw0rd")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(containsString("not correct")));
        mockMvc.perform(as(token, put("/api/settings/password")).content(passwords("Passw0rdOk", "short")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(as(token, put("/api/settings/password")).content(passwords("Passw0rdOk", "Passw0rdOk")))
                .andExpect(status().isBadRequest());

        String body = mockMvc.perform(as(token, put("/api/settings/password")).content(passwords("Passw0rdOk", "NewPassw0rd")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String fresh = objectMapper.readTree(body).get("token").asText();

        mockMvc.perform(as(token, get("/api/auth/me"))).andExpect(status().isUnauthorized());
        mockMvc.perform(as(fresh, get("/api/auth/me"))).andExpect(status().isOk());
        login("Passw0rdOk", 401);
        login("NewPassw0rd", 200);
    }

    // ---------------------------------------------------------------- helpers

    private static String passwords(String current, String next) {
        return "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(current, next);
    }

    private void login(String password, int expected) throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"pwd-accept@example.test\",\"password\":\"%s\"}".formatted(password)))
                .andExpect(status().is(expected));
    }

    private void report(String learning) {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(
                "{\"strengths\":[{\"title\":\"Java\",\"detail\":\"d\",\"evidence\":\"e\"}],\"learningPriorities\":[" + learning + "]}",
                1, 1, "m"));
    }

    private static String job(String requirements) {
        return "{\"job\":{\"company\":\"Globex Labs\",\"jobTitle\":\"Backend Engineer\",\"location\":\"Berlin\"},\"requirements\":["
                + requirements + "],\"assessment\":\"A short assessment.\"";
    }

    private void aiReturns(String head, String extra) {
        String body = head + (extra.contains("\"cvStrategy\"") ? "" : ",\"cvStrategy\":{\"recommendation\":\"Lead with backend work.\"}")
                + (extra.isEmpty() ? "" : "," + extra) + "}";
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(body, 1, 1, "test-model"));
    }

    private static String req(String category, String name, String match) {
        return ("{\"category\":\"%s\",\"name\":\"%s\",\"description\":\"d\",\"importance\":\"MANDATORY\",\"minimumLevel\":null,"
                + "\"sourceEvidence\":\"%s\",\"matchStatus\":\"%s\",\"userEvidence\":null,\"alternativeGroup\":null}")
                .formatted(category, name, name, match);
    }

    private static String experience(String quote, String match) {
        return req("EXPERIENCE", quote, match);
    }

    private JsonNode analyze(String token, String text) throws Exception {
        return objectMapper.readTree(mockMvc.perform(as(token, post("/api/opportunities/analyze"))
                        .content("{\"input\":" + objectMapper.writeValueAsString(text) + ",\"force\":false}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private String user(String tag) throws Exception {
        String res = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"U\",\"lastName\":\"T\",\"email\":\"%s-accept@example.test\",\"password\":\"Passw0rdOk\"}".formatted(tag)))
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
