package com.careerpilot.profile;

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
import com.careerpilot.ai.AiRateLimitExceededException;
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
import org.springframework.test.web.servlet.MvcResult;

/**
 * AI CV ayrıştırma akışı — {@link OpenRouterClient} gerçek ağ çağrısı yapmaması için
 * {@code @MockitoBean} ile değiştirilir (bu projede bu türde bir mock'un ilk kullanımı,
 * bkz. docs/CHALLENGES.md). Her test izole bir veritabanı işlemine sarılır (bkz.
 * {@code @IntegrationTest}).
 */
@IntegrationTest
@WithMockUser(roles = "USER")
class CvParsingModuleTest {

    private static final String VALID_EXTRACTION_JSON = """
            {
              "education": [ { "institution": "MIT", "degree": "BSc", "fieldOfStudy": "Computer Science" } ],
              "workExperience": [ { "company": "Acme", "title": "Backend Engineer", "employmentType": "FULL_TIME", "current": true } ],
              "internships": [],
              "technicalSkills": [ { "name": "Java", "category": "Language", "evidence": "5 years of Java" } ],
              "projects": [],
              "certifications": [],
              "languages": [ { "name": "English", "proficiency": "FLUENT" } ]
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ResumeParseResultRepository parseResultRepository;

    @MockitoBean
    private OpenRouterClient openRouterClient;

    private Long resumeId;

    @BeforeEach
    void createResumeWithExtractedText() throws Exception {
        // .with(user(...)) regardless of the per-method @WithMockUser/@WithAnonymousUser override —
        // setup must succeed even for the unauthenticated-access test (same rationale as
        // JobAnalysisModuleTest/CvOptimizationModuleTest).
        String response = mockMvc.perform(post("/api/resumes/manual")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("{\"type\":\"MASTER\",\"extractedText\":\"Jane Doe. MIT graduate. "
                                + "Backend Engineer at Acme since 2022. Fluent in English.\"}"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        resumeId = objectMapper.readTree(response).get("id").asLong();
    }

    @Test
    void successfulParseReturnsStructuredDataAndIsCachedOnSecondCall() throws Exception {
        when(openRouterClient.complete(any()))
                .thenReturn(new AiCompletionResult(VALID_EXTRACTION_JSON, 120, 80, "test-model"));

        mockMvc.perform(post("/api/resumes/" + resumeId + "/parse"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.extractedData.education[0].institution").value("MIT"))
                .andExpect(jsonPath("$.extractedData.technicalSkills[0].name").value("Java"))
                .andExpect(jsonPath("$.inputTokens").value(120));

        // Aynı resume/model/prompt için ikinci çağrı önbellekten dönmeli — AI tekrar çağrılmamalı.
        mockMvc.perform(post("/api/resumes/" + resumeId + "/parse"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"));

        verify(openRouterClient, times(1)).complete(any());
    }

    /**
     * Regresyon testi: canlı OpenRouter testinde bulunan gerçek bir hata için (bkz.
     * docs/CHALLENGES.md) — {@code force=true} ile önceden başarılı bir sonuç üzerine yeniden
     * ayrıştırma, eski {@code SUCCESS} satırını silip yenisini eklemeye çalışıyordu; Hibernate'in
     * varsayılan flush sırası (insert'ler delete'lerden önce) aynı transaction içinde
     * {@code uq_resume_parse_result_cache_key} ihlaline (500) yol açıyordu — AI çağrısı başarıyla
     * tamamlanıp token harcandıktan SONRA.
     */
    @Test
    void forceReparseAfterSuccessfulCacheUpdatesTheSameRowInsteadOfConflicting() throws Exception {
        when(openRouterClient.complete(any()))
                .thenReturn(new AiCompletionResult(VALID_EXTRACTION_JSON, 120, 80, "test-model"));

        mockMvc.perform(post("/api/resumes/" + resumeId + "/parse")).andExpect(status().isOk());

        // force=true, aynı cache_key'e sahip bir SUCCESS satırı zaten varken — 500 fırlatmamalı.
        mockMvc.perform(post("/api/resumes/" + resumeId + "/parse?force=true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"));

        verify(openRouterClient, times(2)).complete(any());
        assertThat(parseResultRepository.findByResumeIdOrderByCreatedAtDesc(resumeId)).hasSize(1);
    }

    @Test
    void malformedJsonFromAiIsPersistedAsFailedAndReturns502() throws Exception {
        when(openRouterClient.complete(any()))
                .thenReturn(new AiCompletionResult("this is not valid json", 50, 0, "test-model"));

        mockMvc.perform(post("/api/resumes/" + resumeId + "/parse"))
                .andExpect(status().isBadGateway());

        assertThat(parseResultRepository.findByResumeIdOrderByCreatedAtDesc(resumeId))
                .hasSize(1)
                .first()
                .satisfies(result -> assertThat(result.getStatus()).isEqualTo(ParseStatus.FAILED));
    }

    @Test
    void timeoutIsSurfacedAsGatewayTimeoutAndPersistedAsFailed() throws Exception {
        when(openRouterClient.complete(any())).thenThrow(new AiTimeoutException(new RuntimeException("boom")));

        mockMvc.perform(post("/api/resumes/" + resumeId + "/parse"))
                .andExpect(status().isGatewayTimeout());

        assertThat(parseResultRepository.findByResumeIdOrderByCreatedAtDesc(resumeId))
                .hasSize(1)
                .first()
                .satisfies(result -> assertThat(result.getStatus()).isEqualTo(ParseStatus.FAILED));
    }

    @Test
    void rateLimitIsSurfacedAsTooManyRequests() throws Exception {
        when(openRouterClient.complete(any()))
                .thenThrow(new AiRateLimitExceededException("Local rate limit exceeded"));

        mockMvc.perform(post("/api/resumes/" + resumeId + "/parse"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void applyOnlyCreatesApprovedItemsAndLeavesExistingProfileDataUntouched() throws Exception {
        // Önceden var olan bir Education kaydı — apply sonrasında değişmeden kalmalı.
        mockMvc.perform(post("/api/education")
                        .contentType("application/json")
                        .content("{\"institution\":\"Pre-existing University\",\"degree\":\"MSc\"}"))
                .andExpect(status().isCreated());

        when(openRouterClient.complete(any()))
                .thenReturn(new AiCompletionResult(VALID_EXTRACTION_JSON, 120, 80, "test-model"));
        MvcResult parseResult = mockMvc.perform(post("/api/resumes/" + resumeId + "/parse"))
                .andExpect(status().isOk())
                .andReturn();
        long parseResultId = objectMapper.readTree(parseResult.getResponse().getContentAsString()).get("id").asLong();

        String applyBody = """
                {
                  "education": [ { "institution": "MIT", "degree": "BSc", "fieldOfStudy": "Computer Science" } ],
                  "languages": [ { "name": "English", "proficiency": "FLUENT" } ]
                }
                """;
        mockMvc.perform(post("/api/resumes/" + resumeId + "/parse/" + parseResultId + "/apply")
                        .contentType("application/json")
                        .content(applyBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.educationCreated").value(1))
                .andExpect(jsonPath("$.languagesCreated").value(1))
                .andExpect(jsonPath("$.workExperienceCreated").value(0))
                .andExpect(jsonPath("$.skillsCreated").value(0));

        mockMvc.perform(get("/api/education"))
                .andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(get("/api/education"))
                .andExpect(jsonPath("$[?(@.institution == 'Pre-existing University')].degree").value("MSc"));
        mockMvc.perform(get("/api/languages"))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void applyingAFailedParseResultIsRejected() throws Exception {
        when(openRouterClient.complete(any())).thenThrow(new AiTimeoutException(new RuntimeException("boom")));
        mockMvc.perform(post("/api/resumes/" + resumeId + "/parse")).andExpect(status().isGatewayTimeout());

        long failedParseResultId = parseResultRepository.findByResumeIdOrderByCreatedAtDesc(resumeId)
                .get(0)
                .getId();

        mockMvc.perform(post("/api/resumes/" + resumeId + "/parse/" + failedParseResultId + "/apply")
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    /** Sprint 3E, task 3: diğer dört AI özelliğinin ({@code JobAnalysisModuleTest},
     * {@code CvOptimizationModuleTest}, {@code InterviewPreparationModuleTest},
     * {@code RoadmapModuleTest}) hepsinde var olan "yetkisiz erişim" regresyon testi, CV
     * Parsing'de eksikti. */
    @Test
    @WithAnonymousUser
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(post("/api/resumes/" + resumeId + "/parse")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/resumes/" + resumeId + "/parse/latest")).andExpect(status().isUnauthorized());
    }
}
