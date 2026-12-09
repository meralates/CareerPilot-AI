package com.careerpilot;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.ai.AiTimeoutException;
import com.careerpilot.ai.OpenRouterClient;
import com.careerpilot.job.JobPostingRepository;
import com.careerpilot.profile.UserProfileRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Sprint 5 (Resume AI hatası): AI hatasında FAILED kaydı eskiden istisna yüzünden geri alınıyordu
 * (hata nedeni hiç saklanmıyordu). Transaction sınırı davranışı olduğu için non-transactional test.
 */
@NonTransactionalIntegrationTest
@WithMockUser(roles = "USER")
class ResumeParseFailurePersistenceTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @Autowired private JobPostingRepository jobs;
    @Autowired private UserProfileRepository profiles;
    @MockitoBean private OpenRouterClient openRouterClient;

    @AfterEach
    void cleanUp() {
        jobs.deleteAll();
        profiles.deleteAll();
    }

    @Test
    void aFailedAiCallIsKeptAsAFailedParseResultWithItsReason() throws Exception {
        String created = mvc.perform(post("/api/resumes/manual").contentType("application/json")
                        .content("{\"type\":\"MASTER\",\"extractedText\":\"Fictional CV text for Jane Doe.\"}"))
                .andReturn().getResponse().getContentAsString();
        long id = mapper.readTree(created).get("id").asLong();
        when(openRouterClient.complete(any())).thenThrow(new AiTimeoutException(new RuntimeException("slow")));

        mvc.perform(post("/api/resumes/" + id + "/parse")).andExpect(status().isGatewayTimeout());

        mvc.perform(get("/api/resumes/" + id + "/parse/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.errorMessage").isNotEmpty());
    }
}
