package com.careerpilot.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.IntegrationTest;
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
 * FR-06 Bulk Job Analysis — mevcut {@code JobAnalysis}/{@code Requirement} sonuçları üzerinden
 * deterministik aggregation. {@link OpenRouterClient} yalnızca test verisini hazırlamak için
 * (gerçek {@code JobAnalysisService.analyze} akışını tetiklemek amacıyla) mock'lanır — Bulk Job
 * Analysis'in kendisi hiçbir AI çağrısı yapmaz, bu da ayrıca {@code noAiCallIsMadeByBulkAnalysisItself}
 * testiyle doğrulanır.
 */
@IntegrationTest
@WithMockUser(roles = "USER")
class BulkJobAnalysisModuleTest {

    private static final String POSTING_A_REQUIREMENTS = """
            {
              "requirements": [
                { "category": "SKILL", "name": "Java", "description": "Backend language",
                  "importance": "MANDATORY", "minimumLevel": null, "sourceEvidence": "Java required",
                  "matchStatus": "MET", "userEvidence": "5 years of Java" },
                { "category": "SKILL", "name": "Kubernetes", "description": "Container orchestration",
                  "importance": "PREFERRED", "minimumLevel": null, "sourceEvidence": "Kubernetes is a plus",
                  "matchStatus": "MISSING", "userEvidence": null }
              ]
            }
            """;

    // Deliberately different casing/spacing for "Java" to test deterministic normalization (FR-06).
    private static final String POSTING_B_REQUIREMENTS = """
            {
              "requirements": [
                { "category": "SKILL", "name": "java", "description": "Backend language",
                  "importance": "MANDATORY", "minimumLevel": null, "sourceEvidence": "Java required",
                  "matchStatus": "MET", "userEvidence": "5 years of Java" },
                { "category": "SKILL", "name": "Docker", "description": "Containerization",
                  "importance": "PREFERRED", "minimumLevel": null, "sourceEvidence": "Docker is a plus",
                  "matchStatus": "MISSING", "userEvidence": null },
                { "category": "EXPERIENCE", "name": "3+ years backend experience",
                  "description": "Minimum professional backend experience",
                  "importance": "MANDATORY", "minimumLevel": "3 years",
                  "sourceEvidence": "At least 3 years required", "matchStatus": "MET",
                  "userEvidence": "5 years of experience" }
              ]
            }
            """;

    private static final String NO_TECHNICAL_REQUIREMENTS = """
            {
              "requirements": [
                { "category": "EDUCATION", "name": "Bachelor's degree", "description": "Degree required",
                  "importance": "MANDATORY", "minimumLevel": null, "sourceEvidence": "Degree required",
                  "matchStatus": "MET", "userEvidence": "B.Sc." }
              ]
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private OpenRouterClient openRouterClient;

    @BeforeEach
    void createMasterCv() throws Exception {
        mockMvc.perform(post("/api/resumes/manual")
                .with(user("admin").roles("USER"))
                .contentType("application/json")
                .content("{\"type\":\"MASTER\",\"extractedText\":\"Jane Doe. 5 years of Java experience.\"}"));
    }

    private Long createJobPosting(String position) throws Exception {
        String response = mockMvc.perform(post("/api/jobs")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("{\"company\":\"Acme\",\"position\":\"" + position + "\",\"fullText\":\"Looking for a " + position + "\"}"))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }

    private void analyzeWith(Long jobId, String rawAiJson) throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(rawAiJson, 100, 50, "test-model"));
        mockMvc.perform(post("/api/jobs/" + jobId + "/analysis")).andExpect(status().isOk());
    }

    @Test
    void frequencyIsDedupedPerPostingAndNormalizedDeterministically() throws Exception {
        Long jobA = createJobPosting("Backend Engineer A");
        Long jobB = createJobPosting("Backend Engineer B");
        analyzeWith(jobA, POSTING_A_REQUIREMENTS);
        analyzeWith(jobB, POSTING_B_REQUIREMENTS);

        mockMvc.perform(post("/api/bulk-job-analysis")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("{\"jobPostingIds\":[" + jobA + "," + jobB + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedCount").value(2))
                .andExpect(jsonPath("$.analyzedCount").value(2))
                .andExpect(jsonPath("$.notAnalyzedCount").value(0))
                .andExpect(jsonPath("$.coverageRate").value(100.0))
                // "Java" (posting A) and "java" (posting B) must collapse into ONE entry, occurring in 2 postings.
                .andExpect(jsonPath("$.technologyFrequency[?(@.name=='Java')].occurrenceCount").value(2))
                .andExpect(jsonPath("$.technologyFrequency[?(@.name=='Java')].mandatoryCount").value(2))
                .andExpect(jsonPath("$.technologyFrequency[?(@.name=='Java')].metCount").value(2))
                // Kubernetes only in posting A, Docker only in posting B — each occurs once.
                .andExpect(jsonPath("$.technologyFrequency[?(@.name=='Kubernetes')].occurrenceCount").value(1))
                .andExpect(jsonPath("$.technologyFrequency[?(@.name=='Docker')].occurrenceCount").value(1))
                // EXPERIENCE category requirements must never appear in the technology frequency list.
                .andExpect(jsonPath("$.technologyFrequency[?(@.name==\"3+ years backend experience\")]").isEmpty())
                // Both missing technologies should surface as personal skill gaps.
                .andExpect(jsonPath("$.topSkillGaps[?(@.name=='Kubernetes')]").exists())
                .andExpect(jsonPath("$.topSkillGaps[?(@.name=='Docker')]").exists())
                .andExpect(jsonPath("$.importanceDistribution.mandatory").value(2))
                .andExpect(jsonPath("$.importanceDistribution.preferred").value(2))
                .andExpect(jsonPath("$.matchDistribution.met").value(2))
                .andExpect(jsonPath("$.matchDistribution.missing").value(2))
                .andExpect(jsonPath("$.disclaimer").isNotEmpty());
    }

    @Test
    void notAnalyzedPostingsAreListedSeparatelyAndExcludedFromFrequency() throws Exception {
        Long analyzedJob = createJobPosting("Backend Engineer");
        Long unanalyzedJob = createJobPosting("Frontend Engineer");
        analyzeWith(analyzedJob, POSTING_A_REQUIREMENTS);

        mockMvc.perform(post("/api/bulk-job-analysis")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("{\"jobPostingIds\":[" + analyzedJob + "," + unanalyzedJob + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedCount").value(2))
                .andExpect(jsonPath("$.analyzedCount").value(1))
                .andExpect(jsonPath("$.notAnalyzedCount").value(1))
                .andExpect(jsonPath("$.coverageRate").value(50.0))
                .andExpect(jsonPath("$.notAnalyzedJobPostings[0].jobPostingId").value(unanalyzedJob))
                .andExpect(jsonPath("$.notAnalyzedJobPostings[0].hasAnalysis").value(false));
    }

    @Test
    void outdatedPostingsAreFlaggedButStillCountedAsAnalyzed() throws Exception {
        Long jobId = createJobPosting("Backend Engineer");
        analyzeWith(jobId, POSTING_A_REQUIREMENTS);

        mockMvc.perform(post("/api/skills")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("""
                                { "name": "Kubernetes", "currentLevel": 3, "targetLevel": 5,
                                  "learningStatus": "IN_PROGRESS", "resources": [] }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/bulk-job-analysis")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("{\"jobPostingIds\":[" + jobId + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.analyzedCount").value(1))
                .andExpect(jsonPath("$.outdatedCount").value(1))
                .andExpect(jsonPath("$.outdatedJobPostings[0].jobPostingId").value(jobId));
    }

    @Test
    void selectedPostingsWithNoTechnicalRequirementsProduceEmptyFrequencyWithoutError() throws Exception {
        Long jobId = createJobPosting("Backend Engineer");
        analyzeWith(jobId, NO_TECHNICAL_REQUIREMENTS);

        mockMvc.perform(post("/api/bulk-job-analysis")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("{\"jobPostingIds\":[" + jobId + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.analyzedCount").value(1))
                .andExpect(jsonPath("$.technologyFrequency").isEmpty())
                .andExpect(jsonPath("$.topSkillGaps").isEmpty())
                .andExpect(jsonPath("$.importanceDistribution.mandatory").value(0));
    }

    @Test
    void emptyJobPostingIdsListIsRejected() throws Exception {
        mockMvc.perform(post("/api/bulk-job-analysis")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("{\"jobPostingIds\":[]}"))
                .andExpect(status().isBadRequest());
    }

    /** Arayüz dili İngilizce'dir (bkz. CLAUDE.md) — Spring'in yerleşik {@code @NotEmpty} mesajı
     * JVM'in varsayılan yerel ayarına göre Türkçeleşebiliyordu (bkz. docs/CHALLENGES.md), bu test
     * o düzeltmenin (bkz. {@code CareerPilotBackendApplication}'daki static {@code Locale.setDefault})
     * regresyonunu yakalar. */
    @Test
    void validationErrorMessageForEmptyJobPostingIdsIsEnglishNotLocalized() throws Exception {
        mockMvc.perform(post("/api/bulk-job-analysis")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("{\"jobPostingIds\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0]").value("jobPostingIds: must not be empty"));
    }

    @Test
    void candidatesListReportsAnalysisStatusPerPosting() throws Exception {
        Long analyzedJob = createJobPosting("Backend Engineer");
        Long unanalyzedJob = createJobPosting("Frontend Engineer");
        analyzeWith(analyzedJob, POSTING_A_REQUIREMENTS);

        mockMvc.perform(get("/api/bulk-job-analysis/candidates").with(user("admin").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.jobPostingId==" + analyzedJob + ")].hasAnalysis").value(true))
                .andExpect(jsonPath("$[?(@.jobPostingId==" + unanalyzedJob + ")].hasAnalysis").value(false));
    }

    @Test
    void noAiCallIsMadeByBulkAnalysisItself() throws Exception {
        Long jobId = createJobPosting("Backend Engineer");
        analyzeWith(jobId, POSTING_A_REQUIREMENTS);
        org.mockito.Mockito.clearInvocations(openRouterClient);

        mockMvc.perform(post("/api/bulk-job-analysis")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("{\"jobPostingIds\":[" + jobId + "]}"))
                .andExpect(status().isOk());

        org.mockito.Mockito.verifyNoInteractions(openRouterClient);
    }

    @Test
    @WithAnonymousUser
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(post("/api/bulk-job-analysis").contentType("application/json").content("{\"jobPostingIds\":[1]}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/bulk-job-analysis/candidates")).andExpect(status().isUnauthorized());
    }
}
