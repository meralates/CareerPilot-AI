package com.careerpilot.profile;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.IntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class SkillImportTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;

    @Test
    void previewsWithoutWritingThenImportsValidRowsWithResources() throws Exception {
        String json = """
                [
                  {"name":"TypeScript","category":"Language","currentLevel":1,"targetLevel":4,
                   "learningStatus":"IN_PROGRESS","learningGoal":"Write typed clients","targetDate":"2027-03-01",
                   "notes":"Weekly practice","resources":[{"title":"Handbook","url":"https://example.com/",
                   "notes":"Narrowing"}]},
                  {"name":" typescript ","currentLevel":0,"targetLevel":1,"learningStatus":"NOT_STARTED"},
                  {"name":"Invalid","currentLevel":1.5,"targetLevel":3,"learningStatus":"COMPLETED"},
                  {"name":"SQL","currentLevel":1,"targetLevel":3,"learningStatus":"NOT_STARTED"}
                ]
                """;

        submit(json, true, List.of()).andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted", hasSize(2)))
                .andExpect(jsonPath("$.errors[0].row").value(2))
                .andExpect(jsonPath("$.errors[1].field").value("currentLevel"))
                .andExpect(jsonPath("$.importedCount").value(0));
        mvc.perform(get("/api/skills").with(user("owner").roles("USER")))
                .andExpect(jsonPath("$", hasSize(0)));

        submit(json, false, List.of(1, 4)).andExpect(status().isOk())
                .andExpect(jsonPath("$.importedCount").value(2));
        mvc.perform(get("/api/skills").with(user("owner").roles("USER")))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[1].category").value("Language"))
                .andExpect(jsonPath("$[1].currentLevel").value(1))
                .andExpect(jsonPath("$[1].targetLevel").value(4))
                .andExpect(jsonPath("$[1].learningStatus").value("IN_PROGRESS"))
                .andExpect(jsonPath("$[1].targetDate").value("2027-03-01"))
                .andExpect(jsonPath("$[1].learningGoal").value("Write typed clients"))
                .andExpect(jsonPath("$[1].notes").value("Weekly practice"))
                .andExpect(jsonPath("$[1].resources[0].notes").value("Narrowing"));
        submit(json, false, List.of(1, 4)).andExpect(status().isOk())
                .andExpect(jsonPath("$.importedCount").value(0))
                .andExpect(jsonPath("$.errors", hasSize(0)))
                .andExpect(jsonPath("$.duplicates", hasSize(2)));
    }

    @Test
    void rechecksReviewedRowsAndIgnoresUnreviewedRows() throws Exception {
        String json = """
                [
                  {"name":"Java","currentLevel":1,"targetLevel":3,"learningStatus":"NOT_STARTED"},
                  {"name":"Kotlin","currentLevel":1,"targetLevel":3,"learningStatus":"NOT_STARTED"},
                  {"name":"Scala","currentLevel":1,"targetLevel":3,"learningStatus":"NOT_STARTED"}
                ]
                """;
        submit(json, true, List.of()).andExpect(jsonPath("$.accepted", hasSize(3)));
        mvc.perform(post("/api/skills").with(user("owner").roles("USER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":" JAVA ","currentLevel":1,"targetLevel":3,"learningStatus":"NOT_STARTED"}
                        """)).andExpect(status().isCreated());

        submit(json, false, List.of(1, 3)).andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicates[0].row").value(1))
                .andExpect(jsonPath("$.duplicates[0].existingLevel").value(1))
                .andExpect(jsonPath("$.accepted[0].row").value(3))
                .andExpect(jsonPath("$.importedCount").value(1));
    }

    @Test
    void rejectsAnonymousRequestsAndReportsInvalidJsonAndFields() throws Exception {
        mvc.perform(post("/api/skills/import").contentType(MediaType.APPLICATION_JSON)
                .content("{\"json\":\"[]\"}")).andExpect(status().isUnauthorized());
        submit("[ broken", true, List.of()).andExpect(status().isOk())
                .andExpect(jsonPath("$.errors[0].row").value(0));
        submit("""
                [{"name":"Bad","currentLevel":1,"targetLevel":3,"learningStatus":"IN_PROGRESS",
                  "targetDate":"2027-02-30","resources":[null,{"title":"Link","url":"javascript:alert(1)"}]}]
                """, true, List.of()).andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted", hasSize(0)))
                .andExpect(jsonPath("$.errors", hasSize(3)));
    }

    private ResultActions submit(String json, boolean preview, List<Integer> rows) throws Exception {
        return mvc.perform(post("/api/skills/import").with(user("owner").roles("USER"))
                .param("preview", String.valueOf(preview))
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("json", json, "rows", rows))));
    }
}
