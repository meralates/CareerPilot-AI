package com.careerpilot.network;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.IntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@IntegrationTest
@WithMockUser(roles = "USER")
class NetworkModuleTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void defaultCategoriesAreSeeded() throws Exception {
        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'University Alumni')]").exists())
                .andExpect(jsonPath("$[?(@.name == 'Industry Professionals & Recruiters')]").exists());
    }

    @Test
    void duplicateCategoryNameIsRejected() throws Exception {
        mockMvc.perform(post("/api/categories").contentType("application/json").content("{\"name\":\"Mentors\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/categories").contentType("application/json").content("{\"name\":\"Mentors\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void contactCanBeAssignedToMultipleCategories() throws Exception {
        Long categoryA = createCategory("Alumni Group A");
        Long categoryB = createCategory("Alumni Group B");

        String body = """
                {"fullName":"Jane Smith","company":"Acme","contactStatus":"CONTACTED",
                 "referralStatus":"NOT_REQUESTED","categoryIds":[%d,%d]}
                """.formatted(categoryA, categoryB);
        mockMvc.perform(post("/api/contacts").contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categories", hasSize(2)));
    }

    @Test
    void contactSearchFiltersByNameAndCompany() throws Exception {
        createContact("Alice Johnson", "Wayne Enterprises");
        createContact("Bob Builder", "Stark Industries");

        mockMvc.perform(get("/api/contacts").param("search", "wayne"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].fullName").value("Alice Johnson"));
    }

    /**
     * Regresyon testi: {@code search} parametresi hiç gönderilmediğinde (Java {@code null})
     * {@code ContactRepository}'deki aynı null-parametre deseni Network Hub'ın varsayılan
     * (filtresiz) ilk yüklemesini {@code function lower(bytea) does not exist} ile kırıyordu
     * (bkz. CHALLENGES.md #14, {@code CAST(:search AS string)} ile düzeltildi).
     */
    @Test
    void contactListWithoutAnyQueryParametersDoesNotFail() throws Exception {
        createContact("Eve Moneypenny", "MI6");

        mockMvc.perform(get("/api/contacts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void interactionAndReferralHistoryAreTracked() throws Exception {
        Long contactId = createContact("Carol White", "Hooli");

        mockMvc.perform(post("/api/contacts/" + contactId + "/interactions")
                        .contentType("application/json")
                        .content("{\"interactionDate\":\"2026-11-01\",\"followUpDate\":\"2026-12-01\",\"notes\":\"Coffee chat\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/contacts/" + contactId + "/interactions"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].followUpDate").value("2026-12-01"));

        mockMvc.perform(post("/api/contacts/" + contactId + "/referrals")
                        .contentType("application/json")
                        .content("{\"status\":\"REQUESTED\",\"referralDate\":\"2026-11-05\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/contacts/" + contactId + "/referrals")).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void deletingContactRemovesDependentHistory() throws Exception {
        Long contactId = createContact("Dana Scully", "FBI");
        mockMvc.perform(post("/api/contacts/" + contactId + "/interactions")
                .contentType("application/json")
                .content("{\"interactionDate\":\"2026-10-01\"}"));

        mockMvc.perform(delete("/api/contacts/" + contactId)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/contacts/" + contactId)).andExpect(status().isNotFound());
    }

    private Long createCategory(String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/categories")
                        .contentType("application/json")
                        .content("{\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long createContact(String fullName, String company) throws Exception {
        String body = """
                {"fullName":"%s","company":"%s","contactStatus":"NOT_CONTACTED","referralStatus":"NOT_REQUESTED"}
                """.formatted(fullName, company);
        MvcResult result = mockMvc.perform(post("/api/contacts").contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }
}
