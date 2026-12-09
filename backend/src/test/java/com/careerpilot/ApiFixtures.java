package com.careerpilot;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.test.web.servlet.MockMvc;

/** Testler için kurgusal veri üreten, gerçek HTTP uç noktalarını kullanan küçük yardımcı (gerçek veriye dokunmaz). */
public final class ApiFixtures {

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;

    public ApiFixtures(MockMvc mockMvc, ObjectMapper objectMapper) {
        this.mockMvc = mockMvc;
        this.objectMapper = objectMapper;
    }

    public long job(String company, String position, String deadline, String seniority) throws Exception {
        String body = """
                {"company":"%s","position":"%s","fullText":"Fictional job text.",
                 "deadline":%s,"seniority":%s}
                """.formatted(company, position, deadline == null ? "null" : "\"" + deadline + "\"",
                seniority == null ? "null" : "\"" + seniority + "\"");
        return idOf(mockMvc.perform(post("/api/jobs").contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }

    public long application(long jobId, String status, String source, String appliedDate) throws Exception {
        String body = """
                {"jobPostingId":%d,"source":"%s","status":"%s","appliedDate":%s}
                """.formatted(jobId, source, status, appliedDate == null ? "null" : "\"" + appliedDate + "\"");
        return idOf(mockMvc.perform(post("/api/applications").contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }

    /** @param scheduledAt ISO-8601 an (ör. 2027-03-31T21:30:00Z) veya null. */
    public String changeStatus(long applicationId, String status, String responseSource, String scheduledAt)
            throws Exception {
        String body = """
                {"status":"%s","responseSource":%s,"scheduledAt":%s}
                """.formatted(status, responseSource == null ? "null" : "\"" + responseSource + "\"",
                scheduledAt == null ? "null" : "\"" + scheduledAt + "\"");
        return mockMvc.perform(patch("/api/applications/" + applicationId + "/status")
                        .contentType("application/json").content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    public long contact(String name, String company) throws Exception {
        String body = """
                {"fullName":"%s","company":"%s","contactStatus":"CONTACTED","referralStatus":"NOT_REQUESTED"}
                """.formatted(name, company);
        return idOf(mockMvc.perform(post("/api/contacts").contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }

    public long interaction(long contactId, String interactionDate, String followUpDate) throws Exception {
        String body = """
                {"interactionDate":"%s","followUpDate":%s,"notes":"Fictional chat"}
                """.formatted(interactionDate, followUpDate == null ? "null" : "\"" + followUpDate + "\"");
        return idOf(mockMvc.perform(post("/api/contacts/" + contactId + "/interactions")
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }

    public long skill(String name, String learningStatus, String targetDate) throws Exception {
        String body = """
                {"name":"%s","currentLevel":2,"targetLevel":4,"learningStatus":"%s","learningGoal":"Fictional goal",
                 "targetDate":%s}
                """.formatted(name, learningStatus, targetDate == null ? "null" : "\"" + targetDate + "\"");
        return idOf(mockMvc.perform(post("/api/skills").contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }

    private long idOf(String json) throws Exception {
        return objectMapper.readTree(json).get("id").asLong();
    }
}
