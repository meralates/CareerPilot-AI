package com.careerpilot.roadmap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Sprint 6: manuel/AI roadmap, yetkinlik seçimi, süreler, görev CRUD, ilerleme, geçmiş ve izolasyon. Mock AI. */
@IntegrationTest
@WithMockUser(roles = "USER")
class RoadmapControlTest {

    private static String plan(int months) {
        StringBuilder sb = new StringBuilder("{\"months\":[");
        for (int m = 1; m <= months; m++) {
            sb.append(m > 1 ? "," : "").append("""
                    {"monthIndex":%d,"objective":"Month %d goal","prioritySkills":["Kubernetes"],"technicalSubtopics":[],
                     "practicalTasks":[{"description":"Task A of month %d","relatedSkillName":"Kubernetes","relatedProjectName":null,"weekInMonth":2,"priority":"HIGH"},
                                       {"description":"Task B of month %d","relatedSkillName":null,"relatedProjectName":null}],
                     "suggestedPortfolioProjects":[],"completionCriteria":[],"skillGapRationale":"why"}
                    """.formatted(m, m, m, m));
        }
        return sb.append("]}").toString();
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @MockitoBean private OpenRouterClient openRouterClient;

    @BeforeEach
    void profile() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/profile")
                .contentType("application/json").content("{\"fullName\":\"Jane Doe\",\"targetPosition\":\"Backend Engineer\"}"));
        for (String s : new String[] {"Kubernetes", "Photoshop"}) {
            mockMvc.perform(post("/api/skills").contentType("application/json")
                    .content("{\"name\":\"" + s + "\",\"currentLevel\":2,\"resources\":[]}")).andExpect(status().isCreated());
        }
    }

    private JsonNode json(String body) throws Exception {
        return objectMapper.readTree(body);
    }

    private String params(String title, int months, String skills) {
        return "{\"title\":\"%s\",\"targetRole\":\"Backend Engineer\",\"durationMonths\":%d,\"weeklyStudyHours\":6,\"startDate\":\"2027-01-04\",\"skills\":%s,\"personalObjectives\":\"Get promoted\"}"
                .formatted(title, months, skills);
    }

    @Test
    void manualRoadmapSupportsAnyDurationAndNeverCallsAi() throws Exception {
        for (int months : new int[] {1, 2, 3, 6, 9}) {
            mockMvc.perform(post("/api/roadmaps").contentType("application/json").content(params("Plan " + months, months, "[]")))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.origin").value("MANUAL"))
                    .andExpect(jsonPath("$.months", hasSize(months)))
                    .andExpect(jsonPath("$.totalTaskCount").value(0))
                    .andExpect(jsonPath("$.progressPercentage").doesNotExist());
        }
        mockMvc.perform(post("/api/roadmaps").contentType("application/json").content(params("Bad", 25, "[]")))
                .andExpect(status().isBadRequest());
        verify(openRouterClient, never()).complete(any());
        mockMvc.perform(get("/api/roadmaps")).andExpect(jsonPath("$", hasSize(5)));
    }

    @Test
    void aiRoadmapUsesOnlySelectedSkillsAndRequestedDuration() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(plan(2), 300, 200, "test-model"));
        mockMvc.perform(post("/api/roadmaps/generate").contentType("application/json")
                        .content(params("K8s plan", 2, "[{\"skillName\":\"Kubernetes\",\"desiredLevel\":4}]")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.origin").value("AI"))
                .andExpect(jsonPath("$.months", hasSize(2)))
                .andExpect(jsonPath("$.skillTargets[0].skillName").value("Kubernetes"))
                .andExpect(jsonPath("$.skillTargets[0].currentLevel").value(2))
                .andExpect(jsonPath("$.skillTargets[0].desiredLevel").value(4))
                .andExpect(jsonPath("$.months[0].topics[0].title").value("Kubernetes"))
                .andExpect(jsonPath("$.months[0].tasks[0].weekIndex").value(2))
                .andExpect(jsonPath("$.months[0].tasks[0].priority").value("HIGH"))
                .andExpect(jsonPath("$.months[0].tasks[0].dueDate").value("2027-01-17"));

        ArgumentCaptor<AiCompletionRequest> captor = ArgumentCaptor.forClass(AiCompletionRequest.class);
        verify(openRouterClient).complete(captor.capture());
        String userPrompt = captor.getValue().userPrompt();
        assertThat(userPrompt).contains("N (number of months): 2").contains("Weekly study hours: 6")
                .contains("- Kubernetes: current level 2/5, desired level 4/5");
        // Photoshop is in the profile (context) but was NOT selected: it must not appear in the selected-skills block.
        String selectedBlock = userPrompt.substring(userPrompt.indexOf("Skills the candidate chose"), userPrompt.indexOf("Verified candidate"));
        assertThat(selectedBlock).doesNotContain("Photoshop");
    }

    @Test
    void aiGenerationWithoutAnySelectionIsRejected() throws Exception {
        mockMvc.perform(post("/api/roadmaps/generate").contentType("application/json")
                        .content("{\"title\":\"x\",\"targetRole\":\"Dev\",\"durationMonths\":3}"))
                .andExpect(status().isBadRequest());
        verify(openRouterClient, never()).complete(any());
    }

    @Test
    void identicalAiRequestIsServedFromCacheWithoutSecondAiCall() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(plan(1), 1, 1, "test-model"));
        String body = params("Same", 1, "[{\"skillName\":\"Kubernetes\"}]");
        long a = json(mockMvc.perform(post("/api/roadmaps/generate").contentType("application/json").content(body))
                .andReturn().getResponse().getContentAsString()).get("id").asLong();
        long b = json(mockMvc.perform(post("/api/roadmaps/generate").contentType("application/json").content(body))
                .andReturn().getResponse().getContentAsString()).get("id").asLong();
        assertThat(a).isEqualTo(b);
        verify(openRouterClient, org.mockito.Mockito.times(1)).complete(any());
    }

    @Test
    void tasksCanBeAddedEditedMovedCompletedAndDeletedWithBackendProgress() throws Exception {
        long id = json(mockMvc.perform(post("/api/roadmaps").contentType("application/json").content(params("Edit me", 3, "[]")))
                .andReturn().getResponse().getContentAsString()).get("id").asLong();

        String withTopic = mockMvc.perform(post("/api/roadmaps/" + id + "/topics").contentType("application/json")
                        .content("{\"monthIndex\":1,\"title\":\"Docker\",\"priority\":\"HIGH\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.months[0].topics[0].title").value("Docker"))
                .andReturn().getResponse().getContentAsString();
        long topicId = json(withTopic).get("months").get(0).get("topics").get(0).get("id").asLong();

        mockMvc.perform(post("/api/roadmaps/" + id + "/tasks").contentType("application/json")
                .content("{\"title\":\"Write Dockerfile\",\"monthIndex\":1,\"weekIndex\":1,\"topicId\":" + topicId + ",\"priority\":\"HIGH\"}"))
                .andExpect(status().isOk());
        String res = mockMvc.perform(post("/api/roadmaps/" + id + "/tasks").contentType("application/json")
                        .content("{\"title\":\"Compose stack\",\"monthIndex\":1}"))
                .andExpect(jsonPath("$.totalTaskCount").value(2)).andReturn().getResponse().getContentAsString();
        long taskId = json(res).get("months").get(0).get("tasks").get(1).get("id").asLong();

        // month beyond the plan duration is rejected
        mockMvc.perform(post("/api/roadmaps/" + id + "/tasks").contentType("application/json")
                .content("{\"title\":\"Too late\",\"monthIndex\":4}")).andExpect(status().isBadRequest());

        // move to month 3 / week 4 (due date follows the start date), change title & priority
        mockMvc.perform(patch("/api/roadmaps/tasks/" + taskId).contentType("application/json")
                        .content("{\"title\":\"Compose stack v2\",\"monthIndex\":3,\"weekIndex\":4,\"priority\":\"LOW\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.months[0].tasks", hasSize(1)))
                .andExpect(jsonPath("$.months[2].tasks[0].description").value("Compose stack v2"))
                .andExpect(jsonPath("$.months[2].tasks[0].dueDate").value("2027-03-31"))
                .andExpect(jsonPath("$.months[2].tasks[0].userModified").value(true));

        // complete: progress is derived from real task states
        mockMvc.perform(patch("/api/roadmaps/tasks/" + taskId).contentType("application/json").content("{\"status\":\"DONE\"}"))
                .andExpect(jsonPath("$.completedTaskCount").value(1)).andExpect(jsonPath("$.totalTaskCount").value(2))
                .andExpect(jsonPath("$.progressPercentage").value(50.0));

        mockMvc.perform(delete("/api/roadmaps/tasks/" + taskId))
                .andExpect(jsonPath("$.totalTaskCount").value(1)).andExpect(jsonPath("$.progressPercentage").value(0.0));

        // deleting the topic keeps its tasks (ungrouped)
        mockMvc.perform(delete("/api/roadmaps/topics/" + topicId))
                .andExpect(jsonPath("$.months[0].topics", hasSize(0))).andExpect(jsonPath("$.months[0].tasks", hasSize(1)))
                .andExpect(jsonPath("$.months[0].tasks[0].topicId").doesNotExist());
    }

    @Test
    void aiRoadmapIsEditableAndRegenerationKeepsEditedManualAndCompletedTasks() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(plan(2), 1, 1, "test-model"));
        String created = mockMvc.perform(post("/api/roadmaps/generate").contentType("application/json")
                        .content(params("Regen", 2, "[{\"skillName\":\"Kubernetes\"}]")))
                .andReturn().getResponse().getContentAsString();
        long id = json(created).get("id").asLong();
        long editedTask = json(created).get("months").get(0).get("tasks").get(0).get("id").asLong();
        long doneTask = json(created).get("months").get(0).get("tasks").get(1).get("id").asLong();

        mockMvc.perform(patch("/api/roadmaps/tasks/" + editedTask).contentType("application/json").content("{\"title\":\"My own wording\"}"));
        mockMvc.perform(patch("/api/roadmaps/tasks/" + doneTask).contentType("application/json").content("{\"status\":\"DONE\"}"));
        mockMvc.perform(post("/api/roadmaps/" + id + "/tasks").contentType("application/json")
                .content("{\"title\":\"Manual extra\",\"monthIndex\":2}"));

        // without explicit confirmation nothing happens
        mockMvc.perform(post("/api/roadmaps/" + id + "/regenerate").contentType("application/json")
                .content("{\"confirmReplaceUntouched\":false}")).andExpect(status().isBadRequest());

        String regenerated = mockMvc.perform(post("/api/roadmaps/" + id + "/regenerate").contentType("application/json")
                        .content("{\"confirmReplaceUntouched\":true}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String all = regenerated;
        assertThat(all).contains("My own wording").contains("Manual extra");
        JsonNode month1 = json(regenerated).get("months").get(0).get("tasks");
        boolean doneStillThere = false;
        for (JsonNode t : month1) {
            if (t.get("id").asLong() == doneTask) {
                doneStillThere = "DONE".equals(t.get("status").asText());
            }
        }
        assertThat(doneStillThere).isTrue();
        verify(openRouterClient, org.mockito.Mockito.times(2)).complete(any());
    }

    @Test
    void historyKeepsAllPlansAndSeparatesActiveFromCompleted() throws Exception {
        long first = json(mockMvc.perform(post("/api/roadmaps").contentType("application/json").content(params("Old plan", 1, "[]")))
                .andReturn().getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(post("/api/roadmaps/" + first + "/tasks").contentType("application/json")
                .content("{\"title\":\"Done thing\",\"monthIndex\":1}"));
        mockMvc.perform(post("/api/roadmaps").contentType("application/json").content(params("New plan", 2, "[]")));

        mockMvc.perform(patch("/api/roadmaps/" + first).contentType("application/json").content("{\"lifecycle\":\"COMPLETED\"}"))
                .andExpect(jsonPath("$.lifecycle").value("COMPLETED"));
        mockMvc.perform(get("/api/roadmaps?lifecycle=ACTIVE")).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("New plan"));
        mockMvc.perform(get("/api/roadmaps?lifecycle=COMPLETED")).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].totalTaskCount").value(1));
        mockMvc.perform(get("/api/roadmaps")).andExpect(jsonPath("$", hasSize(2)));
        mockMvc.perform(get("/api/roadmaps/" + first)).andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Old plan"));
    }

    private String register(String email) throws Exception {
        String res = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"U\",\"lastName\":\"T\",\"email\":\"%s\",\"password\":\"Passw0rdOk\"}".formatted(email)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("token").asText();
    }

    private MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder b) {
        return b.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }
}
