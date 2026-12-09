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
 * AI iş ilanı uyumluluk analizi akışı (FR-04/Sprint 3B) — {@link OpenRouterClient} gerçek ağ
 * çağrısı yapmaması için {@code @MockitoBean} ile değiştirilir (bkz. {@code CvParsingModuleTest},
 * aynı desen — bu projede bu türde mock'un ikinci kullanımı). Her test izole bir veritabanı
 * işlemine sarılır (bkz. {@code @IntegrationTest}); hiçbir gerçek OpenRouter çağrısı yapılmaz.
 */
@IntegrationTest
@WithMockUser(roles = "USER")
class JobAnalysisModuleTest {

    private static final String MANDATORY_SKILL_MET_PLUS_PREFERRED_MISSING_PLUS_EXPERIENCE_MISSING = """
            {
              "requirements": [
                { "category": "SKILL", "name": "Java", "description": "Backend development in Java",
                  "importance": "MANDATORY", "minimumLevel": "5+ years",
                  "sourceEvidence": "5+ years of Java required",
                  "matchStatus": "MET", "userEvidence": "5 years of Java experience at Acme" },
                { "category": "SKILL", "name": "Kubernetes", "description": "Container orchestration experience",
                  "importance": "PREFERRED", "minimumLevel": null,
                  "sourceEvidence": "Kubernetes experience is a plus",
                  "matchStatus": "MISSING", "userEvidence": null },
                { "category": "EXPERIENCE", "name": "3+ years backend experience",
                  "description": "Minimum professional backend experience",
                  "importance": "MANDATORY", "minimumLevel": "3 years",
                  "sourceEvidence": "At least 3 years of backend experience required",
                  "matchStatus": "MISSING", "userEvidence": null }
              ]
            }
            """;

    // Sprint 3E, task 1a: an AI response that (inconsistently) extracts "Java" twice, with
    // different casing/spacing and different importance, within the SAME response.
    private static final String DUPLICATE_SKILL_DIFFERENT_CASING = """
            {
              "requirements": [
                { "category": "SKILL", "name": "Java", "description": "Backend development in Java",
                  "importance": "PREFERRED", "minimumLevel": null,
                  "sourceEvidence": "Java is a plus",
                  "matchStatus": "MET", "userEvidence": "5 years of Java experience at Acme" },
                { "category": "SKILL", "name": " JAVA ", "description": "Core backend language",
                  "importance": "MANDATORY", "minimumLevel": null,
                  "sourceEvidence": "Java required",
                  "matchStatus": "MET", "userEvidence": "5 years of Java experience at Acme" }
              ]
            }
            """;

    private static final String SINGLE_UNVERIFIED_SKILL = """
            {
              "requirements": [
                { "category": "SKILL", "name": "Distributed tracing", "description": "Experience with distributed tracing tools",
                  "importance": "MANDATORY", "minimumLevel": null,
                  "sourceEvidence": "Experience with distributed tracing is required",
                  "matchStatus": "UNVERIFIED", "userEvidence": null }
              ]
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JobAnalysisRepository jobAnalysisRepository;

    @Autowired
    private RequirementRepository requirementRepository;

    @MockitoBean
    private OpenRouterClient openRouterClient;

    private Long jobId;

    @BeforeEach
    void createJobPostingAndMasterCv() throws Exception {
        // .with(user(...)) regardless of the per-method @WithMockUser/@WithAnonymousUser override —
        // setup must succeed even for the unauthenticated-access test (which replaces the class-level
        // security context for its own @BeforeEach run too).
        String jobResponse = mockMvc.perform(post("/api/jobs")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("""
                                { "company": "Acme", "position": "Backend Engineer",
                                  "fullText": "We require 5+ years of Java and at least 3 years of backend experience. Kubernetes experience is a plus." }
                                """))
                .andReturn().getResponse().getContentAsString();
        jobId = objectMapper.readTree(jobResponse).get("id").asLong();

        mockMvc.perform(post("/api/resumes/manual")
                .with(user("admin").roles("USER"))
                .contentType("application/json")
                .content("{\"type\":\"MASTER\",\"extractedText\":\"Jane Doe. 5 years of Java experience at Acme as a backend engineer.\"}"));
    }

    @Test
    void successfulExtractionComputesCorrectlyWeightedTechnicalScoreAndSeparatesMandatoryExperience() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(
                new AiCompletionResult(MANDATORY_SKILL_MET_PLUS_PREFERRED_MISSING_PLUS_EXPERIENCE_MISSING, 500, 300, "test-model"));

        mockMvc.perform(post("/api/jobs/" + jobId + "/analysis"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                // Mandatory Java MET (weight 2) + preferred Kubernetes MISSING (weight 1) -> 2/3*100 = 66.67.
                // The mandatory EXPERIENCE requirement must NOT dilute this — it is reported separately.
                .andExpect(jsonPath("$.technicalScore").value(66.67))
                .andExpect(jsonPath("$.coverageRate").value(100.0))
                .andExpect(jsonPath("$.experienceEligibility").value("MISSING"))
                .andExpect(jsonPath("$.requirements.length()").value(3))
                .andExpect(jsonPath("$.disclaimer").isNotEmpty())
                .andExpect(jsonPath("$.outdated").value(false));
    }

    @Test
    void missingAndUnverifiedRequirementsAreReportedWithoutFabricatedEvidence() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(
                new AiCompletionResult(SINGLE_UNVERIFIED_SKILL, 100, 50, "test-model"));

        mockMvc.perform(post("/api/jobs/" + jobId + "/analysis"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requirements[0].matchStatus").value("UNVERIFIED"))
                .andExpect(jsonPath("$.requirements[0].userEvidence").doesNotExist());
    }

    @Test
    void insufficientEvidenceAcrossAllTechnicalRequirementsProducesNoMisleadingScore() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(
                new AiCompletionResult(SINGLE_UNVERIFIED_SKILL, 100, 50, "test-model"));

        mockMvc.perform(post("/api/jobs/" + jobId + "/analysis"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.technicalScore").doesNotExist())
                .andExpect(jsonPath("$.coverageRate").value(0.0));
    }

    @Test
    void secondCallIsServedFromCacheAndForceReanalysisUpdatesTheSameRowInPlace() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(
                new AiCompletionResult(MANDATORY_SKILL_MET_PLUS_PREFERRED_MISSING_PLUS_EXPERIENCE_MISSING, 500, 300, "test-model"));

        mockMvc.perform(post("/api/jobs/" + jobId + "/analysis")).andExpect(status().isOk());
        mockMvc.perform(post("/api/jobs/" + jobId + "/analysis")).andExpect(status().isOk());
        verify(openRouterClient, times(1)).complete(any());

        mockMvc.perform(post("/api/jobs/" + jobId + "/analysis?force=true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"));
        verify(openRouterClient, times(2)).complete(any());

        assertThat(jobAnalysisRepository.findByJobPostingIdOrderByCreatedAtDesc(jobId)).hasSize(1);
    }

    @Test
    void duplicateTechnicalRequirementsWithDifferentCasingInOneResponseAreDedupedToOne() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(
                new AiCompletionResult(DUPLICATE_SKILL_DIFFERENT_CASING, 100, 50, "test-model"));

        mockMvc.perform(post("/api/jobs/" + jobId + "/analysis"))
                .andExpect(status().isOk())
                // "Java" and " JAVA " must collapse into a single requirement, keeping the
                // higher-importance (MANDATORY) duplicate — the same precedence rule
                // BulkJobAnalysisService already applies across postings.
                .andExpect(jsonPath("$.requirements.length()").value(1))
                .andExpect(jsonPath("$.requirements[0].importance").value("MANDATORY"));
    }

    @Test
    void malformedJsonFromAiIsPersistedAsFailedAndReturns502() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult("not valid json", 50, 0, "test-model"));

        mockMvc.perform(post("/api/jobs/" + jobId + "/analysis"))
                .andExpect(status().isBadGateway());

        assertThat(jobAnalysisRepository.findByJobPostingIdOrderByCreatedAtDesc(jobId))
                .hasSize(1)
                .first()
                .satisfies(analysis -> assertThat(analysis.getStatus()).isEqualTo(AnalysisStatus.FAILED));
        assertThat(requirementRepository.findByJobAnalysisIdOrderByIdAsc(
                jobAnalysisRepository.findByJobPostingIdOrderByCreatedAtDesc(jobId).get(0).getId())).isEmpty();
    }

    /** Sprint 3E, task 3: {@code malformedJsonFromAiIsPersistedAsFailedAndReturns502} yalnızca
     * {@code extractionValidator.parseAndValidate()}'in attığı ikinci catch bloğunu kapsar — bu
     * test, {@code openRouterClient.complete()}'in kendisinin fırlattığı (ör. zaman aşımı) BİRİNCİ
     * catch bloğunun da FAILED durumunu doğru kaydettiğini doğrular. HTTP durum kodu eşlemesi
     * (504) merkezi {@code AiExceptionHandler}'da zaten {@code CvParsingModuleTest} ile kanıtlıdır
     * — burada asıl eklenen, bu modülün KENDİ {@code persistFailure}'ının da çalıştığıdır. */
    @Test
    void aiTimeoutBeforeAnyCompletionIsPersistedAsFailedAndReturns504() throws Exception {
        when(openRouterClient.complete(any())).thenThrow(new AiTimeoutException(new RuntimeException("boom")));

        mockMvc.perform(post("/api/jobs/" + jobId + "/analysis"))
                .andExpect(status().isGatewayTimeout());

        assertThat(jobAnalysisRepository.findByJobPostingIdOrderByCreatedAtDesc(jobId))
                .hasSize(1)
                .first()
                .satisfies(analysis -> assertThat(analysis.getStatus()).isEqualTo(AnalysisStatus.FAILED));
    }

    @Test
    void analysisIsMarkedOutdatedAfterTheProfileChanges() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(
                new AiCompletionResult(MANDATORY_SKILL_MET_PLUS_PREFERRED_MISSING_PLUS_EXPERIENCE_MISSING, 500, 300, "test-model"));

        mockMvc.perform(post("/api/jobs/" + jobId + "/analysis")).andExpect(status().isOk());
        mockMvc.perform(get("/api/jobs/" + jobId + "/analysis")).andExpect(jsonPath("$.outdated").value(false));

        // Profile changes (a new skill is added) -> the profile snapshot hash changes.
        mockMvc.perform(post("/api/skills")
                        .contentType("application/json")
                        .content("""
                                { "name": "Kubernetes", "currentLevel": 3, "targetLevel": 5,
                                  "learningStatus": "IN_PROGRESS", "resources": [] }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/jobs/" + jobId + "/analysis"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outdated").value(true));

        // Re-analyzing (force) after the change must call the AI again, not reuse the stale cache key.
        mockMvc.perform(post("/api/jobs/" + jobId + "/analysis?force=true")).andExpect(status().isOk());
        verify(openRouterClient, times(2)).complete(any());
        mockMvc.perform(get("/api/jobs/" + jobId + "/analysis")).andExpect(jsonPath("$.outdated").value(false));
    }

    @Test
    void gettingLatestAnalysisWithoutAnyPriorAnalysisReturns404() throws Exception {
        mockMvc.perform(get("/api/jobs/" + jobId + "/analysis")).andExpect(status().isNotFound());
    }

    @Test
    @WithAnonymousUser
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(post("/api/jobs/" + jobId + "/analysis")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/jobs/" + jobId + "/analysis")).andExpect(status().isUnauthorized());
    }
}
