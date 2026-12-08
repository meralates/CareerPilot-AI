package com.careerpilot.job;

import static org.hamcrest.Matchers.hasSize;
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

/** job modülünün network modülüne tek yönlü bağımlılığını uçtan uca doğrular. */
@IntegrationTest
@WithMockUser(roles = "USER")
class JobNetworkCrossLinkTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void jobDetailShowsContactsAtSameCompanyAndCanBeLinkedAsReferral() throws Exception {
        Long contactId = createContact("Ellen Ripley", "Weyland-Yutani");
        // Farklı şirketteki bir kişi sonuçlarda görünmemeli.
        createContact("Peter Venkman", "Ghostbusters Inc");

        MvcResult jobResult = mockMvc.perform(post("/api/jobs")
                        .contentType("application/json")
                        .content("""
                                {"company":"Weyland-Yutani","position":"Systems Engineer","fullText":"..."}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        Long jobId = objectMapper.readTree(jobResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/jobs/" + jobId + "/contacts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].fullName").value("Ellen Ripley"));

        String applicationBody = """
                {"jobPostingId":%d,"referralContactId":%d,"source":"NETWORK","status":"APPLIED"}
                """.formatted(jobId, contactId);
        mockMvc.perform(post("/api/applications").contentType("application/json").content(applicationBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.referralContactId").value(contactId));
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
