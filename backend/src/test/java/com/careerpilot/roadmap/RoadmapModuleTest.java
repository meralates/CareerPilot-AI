package com.careerpilot.roadmap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
 * AI Career Roadmap akışı (FR-07/Sprint 3D) — {@link OpenRouterClient} gerçek ağ çağrısı
 * yapmaması için {@code @MockitoBean} ile değiştirilir (bkz. {@code CvOptimizationModuleTest},
 * aynı desen). Her test izole bir veritabanı işlemine sarılır; hiçbir gerçek OpenRouter çağrısı
 * yapılmaz.
 */
@IntegrationTest
@WithMockUser(roles = "USER")
class RoadmapModuleTest {

    private static final String SIX_MONTH_PLAN = """
            {
              "months": [
                { "monthIndex": 1, "objective": "Strengthen Kubernetes fundamentals",
                  "prioritySkills": ["Kubernetes"], "technicalSubtopics": ["Deployments", "Services"],
                  "practicalTasks": [
                    { "description": "Deploy the Order Service project on a local Kubernetes cluster",
                      "relatedSkillName": "Kubernetes", "relatedProjectName": "Order Service" },
                    { "description": "Read the Kubernetes documentation on autoscaling",
                      "relatedSkillName": null, "relatedProjectName": null }
                  ],
                  "suggestedPortfolioProjects": ["A small microservice with health checks"],
                  "completionCriteria": ["Can explain rollout strategies"],
                  "skillGapRationale": "Profile shows Kubernetes at a beginner level" },
                { "monthIndex": 2, "objective": "Month 2 objective", "prioritySkills": [], "technicalSubtopics": [],
                  "practicalTasks": [{ "description": "Month 2 task", "relatedSkillName": null, "relatedProjectName": null }],
                  "suggestedPortfolioProjects": [], "completionCriteria": [], "skillGapRationale": "..." },
                { "monthIndex": 3, "objective": "Month 3 objective", "prioritySkills": [], "technicalSubtopics": [],
                  "practicalTasks": [{ "description": "Month 3 task", "relatedSkillName": null, "relatedProjectName": null }],
                  "suggestedPortfolioProjects": [], "completionCriteria": [], "skillGapRationale": "..." },
                { "monthIndex": 4, "objective": "Month 4 objective", "prioritySkills": [], "technicalSubtopics": [],
                  "practicalTasks": [{ "description": "Month 4 task", "relatedSkillName": null, "relatedProjectName": null }],
                  "suggestedPortfolioProjects": [], "completionCriteria": [], "skillGapRationale": "..." },
                { "monthIndex": 5, "objective": "Month 5 objective", "prioritySkills": [], "technicalSubtopics": [],
                  "practicalTasks": [{ "description": "Month 5 task", "relatedSkillName": null, "relatedProjectName": null }],
                  "suggestedPortfolioProjects": [], "completionCriteria": [], "skillGapRationale": "..." },
                { "monthIndex": 6, "objective": "Month 6 objective", "prioritySkills": [], "technicalSubtopics": [],
                  "practicalTasks": [{ "description": "Month 6 task", "relatedSkillName": null, "relatedProjectName": null }],
                  "suggestedPortfolioProjects": [], "completionCriteria": [], "skillGapRationale": "..." }
              ]
            }
            """;

    private static final String SINGLE_MONTH_PLAN = """
            { "months": [ { "monthIndex": 1, "objective": "Objective", "prioritySkills": [], "technicalSubtopics": [],
              "practicalTasks": [{ "description": "A task", "relatedSkillName": null, "relatedProjectName": null }],
              "suggestedPortfolioProjects": [], "completionCriteria": [], "skillGapRationale": "..." } ] }
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RoadmapRepository roadmapRepository;

    @Autowired
    private RoadmapTaskRepository roadmapTaskRepository;

    @MockitoBean
    private OpenRouterClient openRouterClient;

    @BeforeEach
    void setTargetPositionAndProfile() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/profile")
                .with(user("admin").roles("USER"))
                .contentType("application/json")
                .content("{\"fullName\":\"Jane Doe\",\"targetPosition\":\"Senior Backend Engineer\"}"));

        mockMvc.perform(post("/api/skills")
                .with(user("admin").roles("USER"))
                .contentType("application/json")
                .content("""
                        { "name": "Kubernetes", "currentLevel": 2, "targetLevel": 5,
                          "learningStatus": "IN_PROGRESS", "resources": [] }
                        """));

        mockMvc.perform(post("/api/projects")
                .with(user("admin").roles("USER"))
                .contentType("application/json")
                .content("""
                        { "name": "Order Service", "status": "IN_PROGRESS", "relatedSkillIds": [] }
                        """));
    }

    @Test
    void generationCreatesSixMonthsWithTasksLinkedByExactNameMatch() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(SIX_MONTH_PLAN, 800, 600, "test-model"));

        mockMvc.perform(post("/api/roadmap"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.horizonMonths").value(6))
                .andExpect(jsonPath("$.months.length()").value(6))
                .andExpect(jsonPath("$.months[0].objective").value("Strengthen Kubernetes fundamentals"))
                .andExpect(jsonPath("$.months[0].tasks.length()").value(2))
                .andExpect(jsonPath("$.months[0].tasks[0].relatedSkillName").value("Kubernetes"))
                .andExpect(jsonPath("$.months[0].tasks[0].relatedProjectName").value("Order Service"))
                .andExpect(jsonPath("$.months[0].tasks[1].relatedSkillName").doesNotExist())
                .andExpect(jsonPath("$.totalTaskCount").value(7))
                .andExpect(jsonPath("$.completedTaskCount").value(0))
                .andExpect(jsonPath("$.progressPercentage").value(0.0))
                .andExpect(jsonPath("$.disclaimer").isNotEmpty())
                .andExpect(jsonPath("$.outdated").value(false));
    }

    @Test
    void missingTargetPositionReturns400() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/profile")
                .with(user("admin").roles("USER"))
                .contentType("application/json")
                .content("{\"fullName\":\"Jane Doe\",\"targetPosition\":null}"));

        mockMvc.perform(post("/api/roadmap")).andExpect(status().isBadRequest());
    }

    @Test
    void secondCallIsServedFromCacheAndForceReanalysisUpdatesTheSameRowInPlace() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(SINGLE_MONTH_PLAN, 400, 300, "test-model"));

        mockMvc.perform(post("/api/roadmap")).andExpect(status().isOk());
        mockMvc.perform(post("/api/roadmap")).andExpect(status().isOk());
        verify(openRouterClient, times(1)).complete(any());

        mockMvc.perform(post("/api/roadmap?force=true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"));
        verify(openRouterClient, times(2)).complete(any());

        // Regression guard for the cache-key partial-unique-index class of bug (CHALLENGES.md #19):
        // force re-analysis against the same inputs must update the existing SUCCESS row in place.
        assertThat(roadmapRepository.findAll()).hasSize(1);
    }

    @Test
    void malformedJsonFromAiIsPersistedAsFailedAndReturns502() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult("not valid json", 50, 0, "test-model"));

        mockMvc.perform(post("/api/roadmap")).andExpect(status().isBadGateway());

        assertThat(roadmapRepository.findAll()).hasSize(1);
        assertThat(roadmapRepository.findAll().get(0).getStatus().name()).isEqualTo("FAILED");
    }

    /** Sprint 3E, task 3: {@code openRouterClient.complete()}'in kendisinin fırlattığı (ör. zaman
     * aşımı) catch bloğunun da FAILED durumunu doğru kaydettiğini doğrular — bkz.
     * {@code JobAnalysisModuleTest.aiTimeoutBeforeAnyCompletionIsPersistedAsFailedAndReturns504},
     * aynı gerekçe. */
    @Test
    void aiTimeoutBeforeAnyCompletionIsPersistedAsFailedAndReturns504() throws Exception {
        when(openRouterClient.complete(any())).thenThrow(new AiTimeoutException(new RuntimeException("boom")));

        mockMvc.perform(post("/api/roadmap")).andExpect(status().isGatewayTimeout());

        assertThat(roadmapRepository.findAll()).hasSize(1);
        assertThat(roadmapRepository.findAll().get(0).getStatus().name()).isEqualTo("FAILED");
    }

    @Test
    void roadmapIsMarkedOutdatedAfterProfileChanges() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(SINGLE_MONTH_PLAN, 400, 300, "test-model"));

        mockMvc.perform(post("/api/roadmap")).andExpect(status().isOk());
        mockMvc.perform(get("/api/roadmap")).andExpect(jsonPath("$.outdated").value(false));

        mockMvc.perform(post("/api/skills")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("""
                                { "name": "Terraform", "currentLevel": 1, "targetLevel": 3,
                                  "learningStatus": "NOT_STARTED", "resources": [] }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/roadmap"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outdated").value(true));

        mockMvc.perform(post("/api/roadmap?force=true")).andExpect(status().isOk());
        verify(openRouterClient, times(2)).complete(any());
        mockMvc.perform(get("/api/roadmap")).andExpect(jsonPath("$.outdated").value(false));
    }

    @Test
    void taskCanBeMarkedDoneAndProgressPercentageIsRecomputed() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(SIX_MONTH_PLAN, 800, 600, "test-model"));
        String response = mockMvc.perform(post("/api/roadmap")).andReturn().getResponse().getContentAsString();
        long firstTaskId = objectMapper.readTree(response).get("months").get(0).get("tasks").get(0).get("id").asLong();

        mockMvc.perform(patch("/api/roadmap/tasks/" + firstTaskId + "/status")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("{\"status\":\"DONE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedTaskCount").value(1))
                .andExpect(jsonPath("$.totalTaskCount").value(7))
                // 1/7 = 14.29%
                .andExpect(jsonPath("$.progressPercentage").value(14.29));

        assertThat(roadmapTaskRepository.findById(firstTaskId).orElseThrow().getStatus())
                .isEqualTo(RoadmapTaskStatus.DONE);
    }

    @Test
    void gettingLatestRoadmapWithoutAnyPriorGenerationReturns404() throws Exception {
        mockMvc.perform(get("/api/roadmap")).andExpect(status().isNotFound());
    }

    @Test
    @WithAnonymousUser
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(post("/api/roadmap")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/roadmap")).andExpect(status().isUnauthorized());
    }
}
