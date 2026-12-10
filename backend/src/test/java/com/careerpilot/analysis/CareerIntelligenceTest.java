package com.careerpilot.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.IntegrationTest;
import com.careerpilot.ai.OpenRouterClient;
import com.careerpilot.ai.dto.AiCompletionRequest;
import com.careerpilot.ai.dto.AiCompletionResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Skill gap, ret/olası uyumsuzluk ayrımı, analiz geçmişi, seçili ilan analizi, kariyer raporu ve izolasyon. Mock AI. */
@IntegrationTest
@WithMockUser(roles = "USER")
class CareerIntelligenceTest {

    private static String analysis(String... reqs) {
        return "{\"requirements\":[" + String.join(",", reqs) + "]}";
    }

    private static String req(String cat, String name, String importance, String match) {
        return "{\"category\":\"%s\",\"name\":\"%s\",\"description\":\"d\",\"importance\":\"%s\",\"minimumLevel\":null,\"sourceEvidence\":\"e\",\"matchStatus\":\"%s\",\"userEvidence\":%s}"
                .formatted(cat, name, importance, match, match.equals("MET") ? "\"has it\"" : "null");
    }

    private static final String REPORT_JSON = """
            {"currentCareerPosition":{"title":"Backend engineer","detail":"d","evidence":"Java level 4"},
             "strengths":[{"title":"Java","detail":"d","evidence":"Java: matched in 2 postings"}],
             "prioritySkillGaps":[{"title":"Docker","detail":"d","evidence":"required in 2 of 2"},{"title":"Haskell","detail":"invented","evidence":"none"}],
             "recurringMandatoryRequirements":[{"title":"Docker","detail":"d","evidence":"mandatory x2"}],
             "suitableTargetRoles":[{"title":"Backend Engineer","detail":"d","evidence":"2 postings"}],
             "applicationStrategy":[],"learningPriorities":[{"title":"Docker","detail":"d","evidence":"gap"}],
             "nextActions":[{"title":"Learn Docker basics","detail":"d","evidence":"gap"}],"dataLimitations":["Small sample"]}
            """;

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @MockitoBean private OpenRouterClient openRouterClient;

    private long job1;
    private long job2;
    private long job3;

    private long id(String json) throws Exception {
        return objectMapper.readTree(json).get("id").asLong();
    }

    private long createJob(String position, String seniority) throws Exception {
        return id(mockMvc.perform(post("/api/jobs").contentType("application/json").content(
                "{\"company\":\"Acme\",\"position\":\"%s\",\"seniority\":\"%s\",\"location\":\"%s office\",\"fullText\":\"text %s\"}"
                        .formatted(position, seniority, seniority, seniority)))
                .andReturn().getResponse().getContentAsString());
    }

    @BeforeEach
    void data() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/profile")
                .contentType("application/json").content("{\"fullName\":\"Jane\",\"targetPosition\":\"Backend Engineer\"}"));
        mockMvc.perform(post("/api/resumes/manual").contentType("application/json")
                .content("{\"type\":\"MASTER\",\"extractedText\":\"Jane. Java developer.\"}"));
        mockMvc.perform(post("/api/skills").contentType("application/json")
                .content("{\"name\":\"Java\",\"currentLevel\":4,\"resources\":[]}")).andExpect(status().isCreated());
        job1 = createJob("Backend Engineer", "Senior");
        job2 = createJob("Backend Engineer", "Mid");
        job3 = createJob("Data Analyst", "Junior");
    }

    private void analyzeJobs() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(
                new AiCompletionResult(analysis(req("SKILL", "Java", "MANDATORY", "MET"), req("SKILL", "Docker", "MANDATORY", "MISSING")), 1, 1, "m"),
                new AiCompletionResult(analysis(req("SKILL", "Java", "PREFERRED", "MET"), req("SKILL", "Docker", "MANDATORY", "MISSING"),
                        req("SKILL", "Rust", "PREFERRED", "MISSING")), 1, 1, "m"));
        mockMvc.perform(post("/api/analysis/run-selected").contentType("application/json")
                        .content("{\"jobPostingIds\":[%d,%d]}".formatted(job1, job2)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.succeeded").value(2)).andExpect(jsonPath("$.failed").value(0));
    }

    @Test
    void runSelectedAnalyzesOnlyChosenJobsAndHistoryIsListed() throws Exception {
        analyzeJobs();
        mockMvc.perform(get("/api/analysis/history")).andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].company").value("Acme"));
        // job3 was never selected -> still no analysis
        mockMvc.perform(get("/api/jobs/" + job3 + "/analysis")).andExpect(status().isNotFound());
        // an unknown id is reported per item, never aborts the batch
        mockMvc.perform(post("/api/analysis/run-selected").contentType("application/json")
                        .content("{\"jobPostingIds\":[999999]}"))
                .andExpect(jsonPath("$.failed").value(1)).andExpect(jsonPath("$.results[0].success").value(false));
    }

    @Test
    void skillGapIsDeterministicHonestAboutCoverageAndUnknownLevels() throws Exception {
        analyzeJobs();
        mockMvc.perform(get("/api/insights/skill-gap"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coverage.totalJobs").value(3))
                .andExpect(jsonPath("$.coverage.analyzedJobs").value(2))
                .andExpect(jsonPath("$.coverage.notAnalyzedJobs").value(1))
                .andExpect(jsonPath("$.coverage.dataSource").value(org.hamcrest.Matchers.containsString("not a market-wide survey")))
                .andExpect(jsonPath("$.insufficientData").value(true))
                .andExpect(jsonPath("$.disclaimer").isNotEmpty())
                // Docker: required (mandatory) in both analyzed postings, missing, not in inventory -> level is null, never 0
                .andExpect(jsonPath("$.skills[?(@.name=='Docker')].occurrenceCount").value(hasItem(2)))
                .andExpect(jsonPath("$.skills[?(@.name=='Docker')].mandatoryCount").value(hasItem(2)))
                .andExpect(jsonPath("$.skills[?(@.name=='Docker')].classification").value(hasItem("MISSING")))
                .andExpect(jsonPath("$.skills[?(@.name=='Docker')].userLevel").value(org.hamcrest.Matchers.contains((Object) null)))
                .andExpect(jsonPath("$.skills[?(@.name=='Docker')].frequencyPercent").value(hasItem(100.0)))
                .andExpect(jsonPath("$.skills[?(@.name=='Java')].classification").value(hasItem("MATCHED")))
                .andExpect(jsonPath("$.skills[?(@.name=='Java')].userLevel").value(hasItem(4)))
                .andExpect(jsonPath("$.priorities[0].name").value("Docker"))
                .andExpect(jsonPath("$.priorities[0].priorityScore").value(6))
                .andExpect(jsonPath("$.targetRole.matchingJobs").value(2))
                .andExpect(jsonPath("$.bySeniority", hasSize(3)));
        // role filter narrows the data set
        mockMvc.perform(get("/api/insights/skill-gap?role=Data")).andExpect(jsonPath("$.coverage.totalJobs").value(1))
                .andExpect(jsonPath("$.coverage.analyzedJobs").value(0)).andExpect(jsonPath("$.skills", hasSize(0)));
    }

    @Test
    void missingSkillCanBecomeALearningGoalWithoutInventingALevel() throws Exception {
        mockMvc.perform(post("/api/insights/skill-gap/learning-goal").contentType("application/json")
                        .content("{\"skillName\":\"Docker\",\"targetLevel\":3}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.currentLevel").value(0))
                .andExpect(jsonPath("$.targetLevel").value(3)).andExpect(jsonPath("$.learningGoalActive").value(true));
        // existing inventory skill: level untouched
        mockMvc.perform(post("/api/insights/skill-gap/learning-goal").contentType("application/json")
                        .content("{\"skillName\":\"java\",\"targetLevel\":5}"))
                .andExpect(jsonPath("$.currentLevel").value(4)).andExpect(jsonPath("$.targetLevel").value(5));
    }

    @Test
    void statedRejectionReasonsAreKeptSeparateFromInferredMismatchesAndNoReplyIsNotARejection() throws Exception {
        analyzeJobs();
        long app1 = id(mockMvc.perform(post("/api/applications").contentType("application/json")
                .content("{\"jobPostingId\":%d,\"source\":\"LINKEDIN\",\"status\":\"APPLIED\"}".formatted(job1))).andReturn().getResponse().getContentAsString());
        mockMvc.perform(post("/api/applications").contentType("application/json")
                .content("{\"jobPostingId\":%d,\"source\":\"LINKEDIN\",\"status\":\"APPLIED\"}".formatted(job2)));
        mockMvc.perform(patch("/api/applications/" + app1 + "/status").contentType("application/json").content("{\"status\":\"REJECTED\"}"));

        // reason cannot be set on a non-rejected application
        long app3 = id(mockMvc.perform(post("/api/applications").contentType("application/json")
                .content("{\"jobPostingId\":%d,\"source\":\"OTHER\",\"status\":\"APPLIED\"}".formatted(job3))).andReturn().getResponse().getContentAsString());
        mockMvc.perform(patch("/api/applications/" + app3 + "/feedback").contentType("application/json")
                .content("{\"rejectionReason\":\"OTHER\"}")).andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/insights/rejections"))
                .andExpect(jsonPath("$.rejectedCount").value(1))
                .andExpect(jsonPath("$.noResponseCount").value(2))   // job2 + job3 applied, no company reply: NOT rejections
                .andExpect(jsonPath("$.reasonNotRecordedCount").value(1))
                .andExpect(jsonPath("$.statedReasons", hasSize(0)))  // nothing was stated by a company
                .andExpect(jsonPath("$.possibleMismatches[0].name").value("Docker"))
                .andExpect(jsonPath("$.inferredNote").value(org.hamcrest.Matchers.containsString("NOT reasons given")));

        mockMvc.perform(patch("/api/applications/" + app1 + "/feedback").contentType("application/json")
                        .content("{\"rejectionReason\":\"SALARY_MISMATCH\",\"companyFeedback\":\"Budget too low\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.rejectionReason").value("SALARY_MISMATCH"));
        mockMvc.perform(get("/api/insights/rejections"))
                .andExpect(jsonPath("$.reasonNotRecordedCount").value(0))
                .andExpect(jsonPath("$.statedReasons[0].reason").value("SALARY_MISMATCH"))
                .andExpect(jsonPath("$.companyFeedback[0].feedback").value("Budget too low"))
                .andExpect(jsonPath("$.possibleMismatches[0].name").value("Docker")); // still separate, unchanged
    }

    private long reportCalls() {
        return mockingDetails(openRouterClient).getInvocations().stream()
                .filter(i -> i.getArguments().length == 1 && i.getArgument(0) instanceof AiCompletionRequest r && r.module().equals("career-report"))
                .count();
    }

    @Test
    void careerReportIsGeneratedOnlyOnRequestPersistedCachedAndGuardedAgainstInventedGaps() throws Exception {
        analyzeJobs();
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(REPORT_JSON, 10, 10, "m"));
        mockMvc.perform(get("/api/reports")).andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/insights/skill-gap")).andExpect(status().isOk());
        assertThat(reportCalls()).isZero(); // viewing pages never triggers a report

        String first = mockMvc.perform(post("/api/reports")).andExpect(status().isOk())
                .andExpect(jsonPath("$.cached").value(false))
                .andExpect(jsonPath("$.report.prioritySkillGaps", hasSize(1)))          // "Haskell" dropped
                .andExpect(jsonPath("$.report.prioritySkillGaps[0].title").value("Docker"))
                .andExpect(jsonPath("$.snapshot.analyzedJobs").value(2))
                .andExpect(jsonPath("$.snapshot.limitations", org.hamcrest.Matchers.not(hasSize(0))))
                .andExpect(jsonPath("$.disclaimer").isNotEmpty()).andReturn().getResponse().getContentAsString();
        long reportId = id(first);

        mockMvc.perform(post("/api/reports")).andExpect(jsonPath("$.cached").value(true)).andExpect(jsonPath("$.id").value(reportId));
        assertThat(reportCalls()).isEqualTo(1);

        mockMvc.perform(post("/api/reports?force=true")).andExpect(jsonPath("$.cached").value(false));
        assertThat(reportCalls()).isEqualTo(2);
        mockMvc.perform(get("/api/reports")).andExpect(jsonPath("$", hasSize(2)));
        mockMvc.perform(get("/api/reports/" + reportId)).andExpect(jsonPath("$.report.currentCareerPosition.title").value("Backend engineer"));
        mockMvc.perform(delete("/api/reports/" + reportId)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/reports/" + reportId)).andExpect(status().isNotFound());
    }

    @Test
    void reportWithoutAnyDataIsRefusedInsteadOfInventingOne() throws Exception {
        // remove the only skill; no analyzed jobs, no applications
        String skills = mockMvc.perform(get("/api/skills")).andReturn().getResponse().getContentAsString();
        for (var s : objectMapper.readTree(skills)) {
            mockMvc.perform(delete("/api/skills/" + s.get("id").asLong()));
        }
        mockMvc.perform(post("/api/reports")).andExpect(status().isBadRequest());
    }

    @Test
    void invalidReportJsonFromAiIsRejectedAndNothingIsSaved() throws Exception {
        analyzeJobs();
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult("not json", 1, 1, "m"));
        mockMvc.perform(post("/api/reports")).andExpect(status().isBadGateway());
        mockMvc.perform(get("/api/reports")).andExpect(jsonPath("$", hasSize(0)));
    }

    // ---------------------------------------------------------------- run as two real users in a separate class below

    static MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder b) {
        return b.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }
}
