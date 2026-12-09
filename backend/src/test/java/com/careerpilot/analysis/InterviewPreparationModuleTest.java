package com.careerpilot.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.IntegrationTest;
import com.careerpilot.ai.AiTimeoutException;
import com.careerpilot.ai.OpenRouterClient;
import com.careerpilot.ai.dto.AiCompletionResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * AI Interview Preparation akışı (FR-10/Sprint 3C) — {@link OpenRouterClient} gerçek ağ çağrısı
 * yapmaması için {@code @MockitoBean} ile değiştirilir (bkz. {@code JobAnalysisModuleTest},
 * {@code CvOptimizationModuleTest} — aynı desen). Her test izole bir veritabanı işlemine
 * sarılır; hiçbir gerçek OpenRouter çağrısı yapılmaz.
 */
@IntegrationTest
@WithMockUser(roles = "USER")
class InterviewPreparationModuleTest {

    private static final String TWO_TOPICS_PLUS_ONE_INVALID = """
            {
              "topics": [
                { "topic": "Kubernetes in production", "subtopics": ["Deployments", "Autoscaling"],
                  "priority": "HIGH", "reason": "The posting requires container orchestration experience, which the profile only partially covers",
                  "keyPoints": ["Explain rollout strategy", "Discuss resource limits"],
                  "relevantProjects": ["CareerPilot AI"], "skillGap": "No production Kubernetes experience in profile" },
                { "topic": "Java backend fundamentals", "subtopics": [],
                  "priority": "MEDIUM", "reason": "Already well covered but likely to come up",
                  "keyPoints": ["Describe a past backend design decision"],
                  "relevantProjects": [], "skillGap": null },
                { "topic": "", "reason": "", "subtopics": [], "keyPoints": [], "relevantProjects": [] }
              ]
            }
            """;

    private static final String SINGLE_TOPIC = """
            {
              "topics": [
                { "topic": "Java backend fundamentals", "subtopics": [], "priority": "LOW",
                  "reason": "Likely to come up", "keyPoints": [], "relevantProjects": [], "skillGap": null }
              ]
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PreparationRepository preparationRepository;

    @MockitoBean
    private OpenRouterClient openRouterClient;

    private Long jobId;

    @BeforeEach
    void createJobPostingAndMasterCv() throws Exception {
        String jobResponse = mockMvc.perform(post("/api/jobs")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("""
                                { "company": "Acme", "position": "Backend Engineer",
                                  "fullText": "We need strong Kubernetes and Java experience." }
                                """))
                .andReturn().getResponse().getContentAsString();
        jobId = objectMapper.readTree(jobResponse).get("id").asLong();

        mockMvc.perform(post("/api/resumes/manual")
                .with(user("admin").roles("USER"))
                .contentType("application/json")
                .content("{\"type\":\"MASTER\",\"extractedText\":\"Jane Doe, backend engineer with Java experience.\"}"));
    }

    @Test
    void topicsMissingIdentityFieldsAreDroppedWhileValidTopicsSurvive() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(
                new AiCompletionResult(TWO_TOPICS_PLUS_ONE_INVALID, 400, 300, "test-model"));

        mockMvc.perform(post("/api/jobs/" + jobId + "/interview-preparation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                // 3 raw topics in, the blank one (no topic/reason) must be dropped.
                .andExpect(jsonPath("$.topics.length()").value(2))
                .andExpect(jsonPath("$.topics[0].topic").value("Kubernetes in production"))
                .andExpect(jsonPath("$.topics[0].priority").value("HIGH"))
                .andExpect(jsonPath("$.topics[0].skillGap").value("No production Kubernetes experience in profile"))
                .andExpect(jsonPath("$.topics[0].relevantProjects[0]").value("CareerPilot AI"))
                .andExpect(jsonPath("$.topics[1].skillGap").doesNotExist())
                .andExpect(jsonPath("$.disclaimer").isNotEmpty())
                .andExpect(jsonPath("$.outdated").value(false));
    }

    @Test
    void secondCallIsServedFromCacheAndForceReanalysisUpdatesTheSameRowInPlace() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(SINGLE_TOPIC, 200, 100, "test-model"));

        mockMvc.perform(post("/api/jobs/" + jobId + "/interview-preparation")).andExpect(status().isOk());
        mockMvc.perform(post("/api/jobs/" + jobId + "/interview-preparation")).andExpect(status().isOk());
        verify(openRouterClient, times(1)).complete(any());

        mockMvc.perform(post("/api/jobs/" + jobId + "/interview-preparation?force=true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"));
        verify(openRouterClient, times(2)).complete(any());

        // Regression guard for the cache-key partial-unique-index class of bug (CHALLENGES.md #19):
        // force re-analysis against the same inputs must update the existing SUCCESS row in place,
        // never insert a second row that would violate uq_preparation_cache_key.
        assertThat(preparationRepository.findByJobPostingIdAndTypeOrderByCreatedAtDesc(jobId, PreparationType.INTERVIEW_GUIDE))
                .hasSize(1);
    }

    @Test
    void malformedJsonFromAiIsPersistedAsFailedAndReturns502() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult("not valid json", 50, 0, "test-model"));

        mockMvc.perform(post("/api/jobs/" + jobId + "/interview-preparation"))
                .andExpect(status().isBadGateway());

        assertThat(preparationRepository.findByJobPostingIdAndTypeOrderByCreatedAtDesc(jobId, PreparationType.INTERVIEW_GUIDE))
                .hasSize(1)
                .first()
                .satisfies(preparation -> assertThat(preparation.getStatus()).isEqualTo(AnalysisStatus.FAILED));
    }

    /** Sprint 3E, task 3: {@code openRouterClient.complete()}'in kendisinin fırlattığı (ör. zaman
     * aşımı) catch bloğunun da FAILED durumunu doğru kaydettiğini doğrular — bkz.
     * {@code JobAnalysisModuleTest.aiTimeoutBeforeAnyCompletionIsPersistedAsFailedAndReturns504},
     * aynı gerekçe. */
    @Test
    void aiTimeoutBeforeAnyCompletionIsPersistedAsFailedAndReturns504() throws Exception {
        when(openRouterClient.complete(any())).thenThrow(new AiTimeoutException(new RuntimeException("boom")));

        mockMvc.perform(post("/api/jobs/" + jobId + "/interview-preparation"))
                .andExpect(status().isGatewayTimeout());

        assertThat(preparationRepository.findByJobPostingIdAndTypeOrderByCreatedAtDesc(jobId, PreparationType.INTERVIEW_GUIDE))
                .hasSize(1)
                .first()
                .satisfies(preparation -> assertThat(preparation.getStatus()).isEqualTo(AnalysisStatus.FAILED));
    }

    @Test
    void preparationIsMarkedOutdatedAfterTheProfileChanges() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(SINGLE_TOPIC, 200, 100, "test-model"));

        mockMvc.perform(post("/api/jobs/" + jobId + "/interview-preparation")).andExpect(status().isOk());
        mockMvc.perform(get("/api/jobs/" + jobId + "/interview-preparation")).andExpect(jsonPath("$.outdated").value(false));

        mockMvc.perform(post("/api/skills")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("""
                                { "name": "Kubernetes", "currentLevel": 3, "targetLevel": 5,
                                  "learningStatus": "IN_PROGRESS", "resources": [] }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/jobs/" + jobId + "/interview-preparation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outdated").value(true));

        mockMvc.perform(post("/api/jobs/" + jobId + "/interview-preparation?force=true")).andExpect(status().isOk());
        verify(openRouterClient, times(2)).complete(any());
        mockMvc.perform(get("/api/jobs/" + jobId + "/interview-preparation")).andExpect(jsonPath("$.outdated").value(false));
    }

    @Test
    void gettingLatestPreparationWithoutAnyPriorRunReturns404() throws Exception {
        mockMvc.perform(get("/api/jobs/" + jobId + "/interview-preparation")).andExpect(status().isNotFound());
    }

    @Test
    @WithAnonymousUser
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(post("/api/jobs/" + jobId + "/interview-preparation")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/jobs/" + jobId + "/interview-preparation")).andExpect(status().isUnauthorized());
    }
}
