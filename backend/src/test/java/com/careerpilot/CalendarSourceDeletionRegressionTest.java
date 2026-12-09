package com.careerpilot;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.calendar.CalendarEventRepository;
import com.careerpilot.job.JobPostingRepository;
import com.careerpilot.network.ContactRepository;
import com.careerpilot.network.InteractionRepository;
import com.careerpilot.profile.SkillRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Sprint 4 transaction-boundary regresyonu: her HTTP çağrısı gerçek bir istek gibi KENDİ transaction'ında
 * çalışır (bkz. {@link NonTransactionalIntegrationTest}). Dashboard/Calendar/Insights okuma uç noktalarının
 * taze oturumda sorunsuz çalıştığını ve kaynak kayıt silindiğinde DB seviyesindeki ON DELETE davranışının
 * (CASCADE / SET NULL) takvime doğru yansıdığını doğrular. Rollback yoktur; veri elle temizlenir.
 */
@NonTransactionalIntegrationTest
@WithMockUser(roles = "USER")
class CalendarSourceDeletionRegressionTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CalendarEventRepository calendarEventRepository;
    @Autowired private InteractionRepository interactionRepository;
    @Autowired private ContactRepository contactRepository;
    @Autowired private JobPostingRepository jobPostingRepository;
    @Autowired private SkillRepository skillRepository;

    @AfterEach
    void cleanUp() {
        calendarEventRepository.deleteAll();
        interactionRepository.deleteAll();
        contactRepository.deleteAll();
        jobPostingRepository.deleteAll(); // CASCADE: application, status_event
        skillRepository.deleteAll();
    }

    @Test
    void deletingRelatedContactOrJobKeepsManualEventAndRemovesAutomaticOnes() throws Exception {
        ApiFixtures fx = new ApiFixtures(mockMvc, objectMapper);
        long jobId = fx.job("RegressionCo", "Engineer", "2028-03-10", null);
        long contactId = fx.contact("Regression Person", "RegressionCo");
        fx.interaction(contactId, "2028-03-01", "2028-03-12");
        mockMvc.perform(post("/api/calendar/events").contentType("application/json").content("""
                {"title":"Linked event","eventType":"PERSONAL","date":"2028-03-14",
                 "jobPostingId":%d,"contactId":%d}
                """.formatted(jobId, contactId))).andExpect(status().isCreated());

        mockMvc.perform(get("/api/calendar").param("from", "2028-03-01").param("to", "2028-03-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));
        mockMvc.perform(get("/api/dashboard")).andExpect(status().isOk());
        mockMvc.perform(get("/api/insights")).andExpect(status().isOk());

        mockMvc.perform(delete("/api/jobs/" + jobId)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/calendar").param("from", "2028-03-01").param("to", "2028-03-31"))
                .andExpect(jsonPath("$", hasSize(2))) // ilan son tarihi gitti
                .andExpect(jsonPath("$[?(@.type=='PERSONAL')].link.type").value("CONTACT"));

        mockMvc.perform(delete("/api/contacts/" + contactId)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/calendar").param("from", "2028-03-01").param("to", "2028-03-31"))
                .andExpect(jsonPath("$", hasSize(1))) // takip gitti, manuel etkinlik kaldı
                .andExpect(jsonPath("$[0].source").value("MANUAL"))
                .andExpect(jsonPath("$[0].link").doesNotExist());
        mockMvc.perform(get("/api/dashboard")).andExpect(status().isOk());
    }
}
