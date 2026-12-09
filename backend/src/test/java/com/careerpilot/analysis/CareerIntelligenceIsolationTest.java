package com.careerpilot.analysis;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.IntegrationTest;
import com.careerpilot.ai.OpenRouterClient;
import com.careerpilot.ai.dto.AiCompletionResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** İki gerçek kullanıcı: rapor, analiz geçmişi, skill gap, ilan içe aktarma ve seçili analiz kullanıcıya özeldir. */
@IntegrationTest
class CareerIntelligenceIsolationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @MockitoBean private OpenRouterClient openRouterClient;

    private String register(String email) throws Exception {
        String res = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"U\",\"lastName\":\"T\",\"email\":\"%s\",\"password\":\"Passw0rdOk\"}".formatted(email)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("token").asText();
    }

    @Test
    void otherUsersCannotSeeReportsHistoryGapOrImportedJobs() throws Exception {
        String alice = register("alice-ci@example.test");
        String bob = register("bob-ci@example.test");
        mockMvc.perform(CareerIntelligenceTest.as(alice, post("/api/skills")).content("{\"name\":\"Java\",\"currentLevel\":3,\"resources\":[]}"))
                .andExpect(status().isCreated());
        long jobId = objectMapper.readTree(mockMvc.perform(CareerIntelligenceTest.as(alice, post("/api/jobs/import/commit"))
                        .content("{\"format\":\"JSON\",\"content\":\"[{\\\"company\\\":\\\"A\\\",\\\"position\\\":\\\"Dev\\\",\\\"description\\\":\\\"x\\\"}]\"}"))
                .andExpect(jsonPath("$.createdCount").value(1)).andReturn().getResponse().getContentAsString())
                .get("created").get(0).get("id").asLong();
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult("""
                {"currentCareerPosition":{"title":"Dev","detail":"d","evidence":"Java 3"},"strengths":[],"prioritySkillGaps":[],
                 "recurringMandatoryRequirements":[],"suitableTargetRoles":[],"applicationStrategy":[],"learningPriorities":[],
                 "nextActions":[],"dataLimitations":[]}""", 1, 1, "m"));
        long reportId = objectMapper.readTree(mockMvc.perform(CareerIntelligenceTest.as(alice, post("/api/reports")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(CareerIntelligenceTest.as(bob, get("/api/reports"))).andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(CareerIntelligenceTest.as(bob, get("/api/reports/" + reportId))).andExpect(status().isNotFound());
        mockMvc.perform(CareerIntelligenceTest.as(bob, delete("/api/reports/" + reportId))).andExpect(status().isNotFound());
        mockMvc.perform(CareerIntelligenceTest.as(bob, get("/api/jobs"))).andExpect(jsonPath("$.items", hasSize(0)));
        mockMvc.perform(CareerIntelligenceTest.as(bob, get("/api/analysis/history"))).andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(CareerIntelligenceTest.as(bob, get("/api/insights/skill-gap")))
                .andExpect(jsonPath("$.coverage.totalJobs").value(0)).andExpect(jsonPath("$.skills", hasSize(0)));
        mockMvc.perform(CareerIntelligenceTest.as(bob, post("/api/analysis/run-selected")).content("{\"jobPostingIds\":[" + jobId + "]}"))
                .andExpect(jsonPath("$.failed").value(1));
        mockMvc.perform(CareerIntelligenceTest.as(bob, get("/api/insights/rejections"))).andExpect(jsonPath("$.submittedCount").value(0));
        // bob's own import of an identical posting is NOT a duplicate of alice's
        mockMvc.perform(CareerIntelligenceTest.as(bob, post("/api/jobs/import/preview"))
                        .content("{\"format\":\"JSON\",\"content\":\"[{\\\"company\\\":\\\"A\\\",\\\"position\\\":\\\"Dev\\\",\\\"description\\\":\\\"x\\\"}]\"}"))
                .andExpect(jsonPath("$.validCount").value(1)).andExpect(jsonPath("$.duplicateCount").value(0));
    }
}
