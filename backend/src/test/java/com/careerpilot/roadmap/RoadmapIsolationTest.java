package com.careerpilot.roadmap;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.IntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Gerçek iki kullanıcı (JWT): başkasının roadmap/konu/görevi her zaman 404. */
@IntegrationTest
class RoadmapIsolationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    private JsonNode json(String body) throws Exception {
        return objectMapper.readTree(body);
    }

    private String params(String title, int months, String skills) {
        return "{\"title\":\"%s\",\"targetRole\":\"Backend Engineer\",\"durationMonths\":%d,\"skills\":%s}".formatted(title, months, skills);
    }

    @Test
    void roadmapsAreInvisibleToOtherUsers() throws Exception {
        String alice = register("alice-rm@example.test");
        String bob = register("bob-rm@example.test");
        String res = mockMvc.perform(as(alice, post("/api/roadmaps")).content(params("Alice plan", 1, "[]")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = json(res).get("id").asLong();
        long taskId = json(mockMvc.perform(as(alice, post("/api/roadmaps/" + id + "/tasks"))
                .content("{\"title\":\"t\",\"monthIndex\":1}")).andReturn().getResponse().getContentAsString())
                .get("months").get(0).get("tasks").get(0).get("id").asLong();

        mockMvc.perform(as(bob, get("/api/roadmaps"))).andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(as(bob, get("/api/roadmaps/" + id))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, patch("/api/roadmaps/" + id)).content("{\"title\":\"x\"}")).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, delete("/api/roadmaps/" + id))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, post("/api/roadmaps/" + id + "/tasks")).content("{\"title\":\"t\",\"monthIndex\":1}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(as(bob, patch("/api/roadmaps/tasks/" + taskId)).content("{\"status\":\"DONE\"}")).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, delete("/api/roadmaps/tasks/" + taskId))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, post("/api/roadmaps/" + id + "/regenerate")).content("{\"confirmReplaceUntouched\":true}"))
                .andExpect(status().isNotFound());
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
