package com.careerpilot.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.IntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Map;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/** Sprint 5: skill/learning-goal ayrımı, profil alanları, fotoğraf ve Word CV export (kurgusal verilerle). */
@IntegrationTest
@WithMockUser(roles = "USER")
class Sprint5ProfileAndSkillsTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4};

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;

    private long createSkill(String name, int level) throws Exception {
        String body = mvc.perform(post("/api/skills").contentType("application/json")
                        .content("{\"name\":\"%s\",\"category\":\"Language\",\"currentLevel\":%d}".formatted(name, level)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.learningGoalActive").value(false))
                .andExpect(jsonPath("$.targetLevel").value(level))
                .andExpect(jsonPath("$.learningStatus").value("NOT_STARTED"))
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get("id").asLong();
    }

    @Test
    void inventorySkillsAreNotLearningGoalsAndGoalLifecycleNeverChangesTheLevel() throws Exception {
        long id = createSkill("Spring Boot", 3);

        mvc.perform(put("/api/skills/" + id + "/learning-goal").contentType("application/json")
                        .content("{\"targetLevel\":5,\"learningStatus\":\"IN_PROGRESS\",\"learningObjective\":\"Go deep\","
                                + "\"targetDate\":\"2027-06-01\",\"resources\":[{\"title\":\"Docs\",\"url\":\"https://example.com/\"}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.learningGoalActive").value(true))
                .andExpect(jsonPath("$.currentLevel").value(3))
                .andExpect(jsonPath("$.resources", hasSize(1)));

        // Editing the inventory fields must not wipe the goal.
        mvc.perform(put("/api/skills/" + id).contentType("application/json")
                        .content("{\"name\":\"Spring Boot\",\"category\":\"Framework\",\"currentLevel\":3,\"notes\":\"n\"}"))
                .andExpect(jsonPath("$.learningGoalActive").value(true))
                .andExpect(jsonPath("$.targetLevel").value(5))
                .andExpect(jsonPath("$.learningGoal").value("Go deep"));

        // Completing the goal does not touch the skill level.
        mvc.perform(put("/api/skills/" + id + "/learning-goal").contentType("application/json")
                        .content("{\"targetLevel\":5,\"learningStatus\":\"COMPLETED\"}"))
                .andExpect(jsonPath("$.currentLevel").value(3));

        mvc.perform(delete("/api/skills/" + id + "/learning-goal"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.learningGoalActive").value(false))
                .andExpect(jsonPath("$.currentLevel").value(3))
                .andExpect(jsonPath("$.resources", hasSize(0)));
        mvc.perform(get("/api/skills")).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void dashboardCountsOnlyInProgressLearningGoals() throws Exception {
        long plain = createSkill("Java", 3);
        long goal = createSkill("Kubernetes", 0);
        mvc.perform(put("/api/skills/" + goal + "/learning-goal").contentType("application/json")
                .content("{\"targetLevel\":2,\"learningStatus\":\"IN_PROGRESS\"}")).andExpect(status().isOk());
        assertThat(plain).isNotEqualTo(goal);

        mvc.perform(get("/api/dashboard"))
                .andExpect(jsonPath("$.learningGoals", hasSize(1)))
                .andExpect(jsonPath("$.learningGoals[0].name").value("Kubernetes"))
                .andExpect(jsonPath("$.overview.learningProgress.inProgressGoals").value(1));
    }

    @Test
    void inventoryImportOnlyNeedsNameAndLevelAndNeverOverwritesExistingSkills() throws Exception {
        createSkill("Spring Boot", 3);
        String json = "[{\"name\":\"spring boot\",\"category\":\"Framework\",\"currentLevel\":1},"
                + "{\"name\":\"Kubernetes\",\"category\":\"DevOps\",\"currentLevel\":0}]";
        mvc.perform(post("/api/skills/import").param("preview", "false").contentType("application/json")
                        .content(mapper.writeValueAsString(Map.of("json", json, "rows", List.of(1, 2)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importedCount").value(1))
                .andExpect(jsonPath("$.errors", hasSize(0)))
                .andExpect(jsonPath("$.duplicates", hasSize(1)))
                .andExpect(jsonPath("$.duplicates[0].existingLevel").value(3))
                .andExpect(jsonPath("$.duplicates[0].importedLevel").value(1));
        mvc.perform(get("/api/skills"))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[?(@.name=='Spring Boot')].currentLevel", org.hamcrest.Matchers.contains(3)))
                .andExpect(jsonPath("$[?(@.name=='Kubernetes')].learningGoalActive", org.hamcrest.Matchers.contains(false)));
    }

    @Test
    void profileContactFieldsSummaryAndPhotoLifecycle() throws Exception {
        createSkill("Java", 4);
        mvc.perform(put("/api/profile").contentType("application/json")
                        .content("{\"fullName\":\"Ada Byron\",\"targetPosition\":\"Backend Engineer\",\"email\":\"ada@example.com\","
                                + "\"linkedinUrl\":\"https://example.com/in/ada\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andExpect(jsonPath("$.professionalSummary").doesNotExist())
                .andExpect(jsonPath("$.generatedSummary").value(org.hamcrest.Matchers.containsString("Java")))
                .andExpect(jsonPath("$.hasPhoto").value(false));
        mvc.perform(put("/api/profile").contentType("application/json")
                        .content("{\"fullName\":\"Ada Byron\",\"linkedinUrl\":\"javascript:alert(1)\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/profile").contentType("application/json")
                        .content("{\"fullName\":\"Ada Byron\",\"professionalSummary\":\"My own words.\"}"))
                .andExpect(jsonPath("$.professionalSummary").value("My own words."));

        mvc.perform(get("/api/profile/photo")).andExpect(status().isNotFound());
        mvc.perform(multipart("/api/profile/photo").file(new MockMultipartFile("file", "p.png", "image/png", PNG)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.hasPhoto").value(true));
        mvc.perform(get("/api/profile/photo")).andExpect(status().isOk()).andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(PNG));
        // Content-Type claims an image but the bytes are not → rejected by signature check.
        mvc.perform(multipart("/api/profile/photo").file(new MockMultipartFile("file", "x.png", "image/png", "not an image".getBytes())))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/profile/photo").file(new MockMultipartFile("file", "big.png", "image/png",
                        new byte[(int) ProfilePhotoService.MAX_BYTES + 1])))
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/api/profile/photo")).andExpect(jsonPath("$.hasPhoto").value(false));
        mvc.perform(get("/api/profile/photo")).andExpect(status().isNotFound());
    }

    @Test
    void wordExportProducesAnOpenableDocumentHonouringTheSelection() throws Exception {
        mvc.perform(put("/api/profile").contentType("application/json")
                .content("{\"fullName\":\"Ada Byron\",\"targetPosition\":\"Backend Engineer\",\"email\":\"ada@example.com\"}"));
        createSkill("Java", 4);
        mvc.perform(post("/api/projects").contentType("application/json")
                .content("{\"name\":\"Fictional Project\",\"status\":\"COMPLETED\",\"relatedSkillIds\":[]}")).andExpect(status().isCreated());

        byte[] all = mvc.perform(post("/api/profile/export/cv").contentType("application/json").content("{}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        String text = extract(all);
        assertThat(text).contains("Ada Byron", "Backend Engineer", "ada@example.com", "Java", "Fictional Project");
        assertThat(all[0]).isEqualTo((byte) 'P'); // zip container

        byte[] partial = mvc.perform(post("/api/profile/export/cv").contentType("application/json")
                        .content("{\"sections\":[\"SKILLS\"],\"projectIds\":[],\"includePhoto\":false}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(extract(partial)).contains("Java").doesNotContain("Fictional Project");
    }

    @Test
    @org.springframework.security.test.context.support.WithAnonymousUser
    void exportAndPhotoRequireAuthentication() throws Exception {
        mvc.perform(post("/api/profile/export/cv").contentType("application/json").content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/profile/photo")).andExpect(status().isUnauthorized());
    }

    private static String extract(byte[] docx) throws Exception {
        try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(docx)); XWPFWordExtractor ex = new XWPFWordExtractor(doc)) {
            return ex.getText();
        }
    }
}
