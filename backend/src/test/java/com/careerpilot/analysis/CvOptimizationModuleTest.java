package com.careerpilot.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
 * AI CV Optimizer akışı (FR-09/Sprint 3C) — {@link OpenRouterClient} gerçek ağ çağrısı yapmaması
 * için {@code @MockitoBean} ile değiştirilir (bkz. {@code JobAnalysisModuleTest}, aynı desen).
 * Her test izole bir veritabanı işlemine sarılır; hiçbir gerçek OpenRouter çağrısı yapılmaz.
 */
@IntegrationTest
@WithMockUser(roles = "USER")
class CvOptimizationModuleTest {

    private static final String MIXED_RECOMMENDATIONS = """
            {
              "recommendations": [
                { "category": "SKILL_TO_HIGHLIGHT", "title": "Highlight Kubernetes",
                  "currentPhrasing": null, "suggestedPhrasing": "Operated Kubernetes clusters in production",
                  "rationale": "The posting asks for container orchestration experience",
                  "priority": "HIGH",
                  "evidence": "Skill: Kubernetes — level 4/5" },
                { "category": "SKILL_TO_HIGHLIGHT", "title": "Fabricated skill with no evidence",
                  "currentPhrasing": null, "suggestedPhrasing": "Expert in Rust",
                  "rationale": "Would look nice", "priority": "LOW", "evidence": null },
                { "category": "WORDING_IMPROVEMENT", "title": "Strengthen the summary line",
                  "currentPhrasing": "Worked on backend stuff",
                  "suggestedPhrasing": "Built and maintained backend services handling production traffic",
                  "rationale": "The current phrasing undersells real backend ownership",
                  "priority": "MEDIUM", "evidence": null }
              ]
            }
            """;

    private static final String SINGLE_RECOMMENDATION = """
            {
              "recommendations": [
                { "category": "WORDING_IMPROVEMENT", "title": "Tighten the summary",
                  "currentPhrasing": "Did some Java work", "suggestedPhrasing": "Developed Java backend services",
                  "rationale": "More specific", "priority": "LOW", "evidence": null }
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
    private Long resumeId;

    @BeforeEach
    void createJobPostingAndApplicationResume() throws Exception {
        // .with(user(...)) regardless of the per-method security annotation override — setup must
        // succeed even for the unauthenticated-access test (same rationale as JobAnalysisModuleTest).
        String jobResponse = mockMvc.perform(post("/api/jobs")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("""
                                { "company": "Acme", "position": "Backend Engineer",
                                  "fullText": "We need strong Kubernetes and Java experience." }
                                """))
                .andReturn().getResponse().getContentAsString();
        jobId = objectMapper.readTree(jobResponse).get("id").asLong();

        String resumeResponse = mockMvc.perform(post("/api/resumes/manual")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("{\"type\":\"APPLICATION\",\"extractedText\":\"Worked on backend stuff. Did some Java work.\"}"))
                .andReturn().getResponse().getContentAsString();
        resumeId = objectMapper.readTree(resumeResponse).get("id").asLong();

        mockMvc.perform(post("/api/resumes/manual")
                .with(user("admin").roles("USER"))
                .contentType("application/json")
                .content("""
                        {"type":"MASTER","extractedText":"Jane Doe, backend engineer."}
                        """));
        mockMvc.perform(post("/api/skills")
                .with(user("admin").roles("USER"))
                .contentType("application/json")
                .content("""
                        { "name": "Kubernetes", "currentLevel": 4, "targetLevel": 5,
                          "learningStatus": "IN_PROGRESS", "resources": [] }
                        """));
    }

    @Test
    void fabricatedSkillWithoutEvidenceIsDroppedWhileGroundedRecommendationsSurvive() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(MIXED_RECOMMENDATIONS, 400, 250, "test-model"));

        mockMvc.perform(post("/api/jobs/" + jobId + "/cv-optimization?resumeId=" + resumeId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                // 3 raw recommendations in, but the fabricated SKILL_TO_HIGHLIGHT with no evidence must be dropped.
                .andExpect(jsonPath("$.recommendations.length()").value(2))
                .andExpect(jsonPath("$.recommendations[0].category").value("SKILL_TO_HIGHLIGHT"))
                .andExpect(jsonPath("$.recommendations[0].evidence").value("Skill: Kubernetes — level 4/5"))
                .andExpect(jsonPath("$.recommendations[1].category").value("WORDING_IMPROVEMENT"))
                .andExpect(jsonPath("$.disclaimer").isNotEmpty())
                .andExpect(jsonPath("$.outdated").value(false));
    }

    @Test
    void secondCallIsServedFromCacheAndForceReanalysisUpdatesTheSameRowInPlace() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(SINGLE_RECOMMENDATION, 200, 100, "test-model"));

        mockMvc.perform(post("/api/jobs/" + jobId + "/cv-optimization?resumeId=" + resumeId)).andExpect(status().isOk());
        mockMvc.perform(post("/api/jobs/" + jobId + "/cv-optimization?resumeId=" + resumeId)).andExpect(status().isOk());
        verify(openRouterClient, times(1)).complete(any());

        mockMvc.perform(post("/api/jobs/" + jobId + "/cv-optimization?resumeId=" + resumeId + "&force=true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"));
        verify(openRouterClient, times(2)).complete(any());

        // Regression guard for the cache-key partial-unique-index class of bug (CHALLENGES.md #19):
        // force re-analysis against the same inputs must update the existing SUCCESS row in place,
        // never insert a second row that would violate uq_preparation_cache_key.
        assertThat(preparationRepository.findByJobPostingIdAndTypeOrderByCreatedAtDesc(jobId, PreparationType.CV_SUGGESTION))
                .hasSize(1);
    }

    @Test
    void malformedJsonFromAiIsPersistedAsFailedAndReturns502() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult("not valid json", 50, 0, "test-model"));

        mockMvc.perform(post("/api/jobs/" + jobId + "/cv-optimization?resumeId=" + resumeId))
                .andExpect(status().isBadGateway());

        assertThat(preparationRepository.findByJobPostingIdAndTypeOrderByCreatedAtDesc(jobId, PreparationType.CV_SUGGESTION))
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

        mockMvc.perform(post("/api/jobs/" + jobId + "/cv-optimization?resumeId=" + resumeId))
                .andExpect(status().isGatewayTimeout());

        assertThat(preparationRepository.findByJobPostingIdAndTypeOrderByCreatedAtDesc(jobId, PreparationType.CV_SUGGESTION))
                .hasSize(1)
                .first()
                .satisfies(preparation -> assertThat(preparation.getStatus()).isEqualTo(AnalysisStatus.FAILED));
    }

    @Test
    void optimizationIsMarkedOutdatedAfterTheApplicationCvTextChanges() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(SINGLE_RECOMMENDATION, 200, 100, "test-model"));

        mockMvc.perform(post("/api/jobs/" + jobId + "/cv-optimization?resumeId=" + resumeId)).andExpect(status().isOk());
        mockMvc.perform(get("/api/jobs/" + jobId + "/cv-optimization?resumeId=" + resumeId))
                .andExpect(jsonPath("$.outdated").value(false));

        mockMvc.perform(put("/api/resumes/" + resumeId + "/extracted-text")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("{\"extractedText\":\"Completely rewritten CV content.\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/jobs/" + jobId + "/cv-optimization?resumeId=" + resumeId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outdated").value(true));

        mockMvc.perform(post("/api/jobs/" + jobId + "/cv-optimization?resumeId=" + resumeId + "&force=true"))
                .andExpect(status().isOk());
        verify(openRouterClient, times(2)).complete(any());
        mockMvc.perform(get("/api/jobs/" + jobId + "/cv-optimization?resumeId=" + resumeId))
                .andExpect(jsonPath("$.outdated").value(false));
    }

    @Test
    void gettingLatestOptimizationWithoutAnyPriorRunReturns404() throws Exception {
        mockMvc.perform(get("/api/jobs/" + jobId + "/cv-optimization?resumeId=" + resumeId))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithAnonymousUser
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(post("/api/jobs/" + jobId + "/cv-optimization?resumeId=" + resumeId)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/jobs/" + jobId + "/cv-optimization?resumeId=" + resumeId)).andExpect(status().isUnauthorized());
    }
}
