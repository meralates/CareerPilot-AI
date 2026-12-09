package com.careerpilot.calendar;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.ApiFixtures;
import com.careerpilot.IntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
@WithMockUser(roles = "USER")
class CalendarModuleTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private ApiFixtures fx;

    @BeforeEach
    void setUp() {
        fx = new ApiFixtures(mockMvc, objectMapper);
    }

    private org.springframework.test.web.servlet.ResultActions month(String from, String to) throws Exception {
        return mockMvc.perform(get("/api/calendar").param("from", from).param("to", to));
    }

    @Test
    void automaticEventsComeFromTheirSourceModules() throws Exception {
        long jobId = fx.job("Acme", "Backend Engineer", "2027-05-10", null);
        long applicationId = fx.application(jobId, "SAVED", "LINKEDIN", null);
        fx.changeStatus(applicationId, "INTERVIEW", "COMPANY_RESPONSE", "2027-05-12T07:00:00Z");
        long contactId = fx.contact("Ada Lovelace", "Globex");
        fx.interaction(contactId, "2027-05-01", "2027-05-15");
        fx.skill("Kubernetes", "IN_PROGRESS", "2027-05-20");

        month("2027-05-01", "2027-05-31")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].type").value("APPLICATION_DEADLINE"))
                .andExpect(jsonPath("$[0].date").value("2027-05-10"))
                .andExpect(jsonPath("$[0].link.type").value("JOB"))
                .andExpect(jsonPath("$[0].link.id").value(jobId))
                .andExpect(jsonPath("$[1].type").value("INTERVIEW"))
                .andExpect(jsonPath("$[1].date").value("2027-05-12"))
                .andExpect(jsonPath("$[1].time").value("10:00:00")) // 07:00Z = 10:00 Istanbul (UTC+3)
                .andExpect(jsonPath("$[2].type").value("NETWORK_FOLLOW_UP"))
                .andExpect(jsonPath("$[2].link.type").value("CONTACT"))
                .andExpect(jsonPath("$[3].type").value("LEARNING_DEADLINE"))
                .andExpect(jsonPath("$[*].source", not(hasItem("MANUAL"))));
    }

    @Test
    void sourceRecordChangesAreReflectedWithoutDuplicates() throws Exception {
        long jobId = fx.job("Initech", "QA Engineer", "2027-06-10", null);
        fx.application(jobId, "SAVED", "OTHER", null);
        long app2 = fx.application(jobId, "SAVED", "OTHER", null); // aynı ilana iki kayıtlı başvuru

        // İlan son tarihi tek satırdır; henüz başvurulmadığı için completed=false.
        month("2027-06-01", "2027-06-30")
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].completed").value(false));

        // Kaynak kayıt değişir: başvuru yapıldı -> takvimdeki satır kendiliğinden completed olur, çoğalmaz.
        fx.changeStatus(app2, "APPLIED", null, null);
        month("2027-06-01", "2027-06-30")
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].completed").value(true));

        // İki mülakat turu iki ayrı satırdır; biri yeniden planlanınca yeni güne taşınır, çoğalmaz.
        long interviewJob = fx.job("Globex", "SRE", null, null);
        long app1 = fx.application(interviewJob, "APPLIED", "OTHER", "2027-06-01");
        fx.changeStatus(app1, "INTERVIEW", null, "2027-06-12T08:00:00Z");
        String history = fx.changeStatus(app1, "INTERVIEW", null, "2027-06-13T08:00:00Z");
        month("2027-06-12", "2027-06-13").andExpect(jsonPath("$[?(@.type=='INTERVIEW')]", hasSize(2)));

        long eventId = objectMapper.readTree(history).get("statusHistory").get(2).get("id").asLong();
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/api/applications/" + app1 + "/status-events/" + eventId + "/schedule")
                        .contentType("application/json").content("{\"scheduledAt\":\"2027-07-02T08:00:00Z\"}"))
                .andExpect(status().isOk());
        month("2027-06-01", "2027-06-30").andExpect(jsonPath("$[?(@.type=='INTERVIEW')]", hasSize(1)));
        month("2027-07-01", "2027-07-31").andExpect(jsonPath("$[?(@.type=='INTERVIEW')]", hasSize(1)));

        // Planı temizlemek mülakatı takvimden kaldırır.
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/api/applications/" + app1 + "/status-events/" + eventId + "/schedule")
                        .contentType("application/json").content("{\"scheduledAt\":null}"))
                .andExpect(status().isOk());
        month("2027-07-01", "2027-07-31").andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void followUpIsMarkedCompletedByALaterInteraction() throws Exception {
        long contactId = fx.contact("Grace Hopper", "Initrode");
        fx.interaction(contactId, "2027-02-01", "2027-02-10");
        month("2027-02-01", "2027-02-28").andExpect(jsonPath("$[0].completed").value(false));

        fx.interaction(contactId, "2027-02-11", null); // takip tarihinden sonra yeni görüşme
        month("2027-02-01", "2027-02-28").andExpect(jsonPath("$[0].completed").value(true));
    }

    @Test
    void istanbulDayBoundariesDoNotShiftDays() throws Exception {
        long jobId = fx.job("Hooli", "SRE", null, null);
        long appId = fx.application(jobId, "APPLIED", "OTHER", "2027-03-01");
        // 21:30Z = ertesi gün 00:30 İstanbul (UTC+3)
        fx.changeStatus(appId, "INTERVIEW", null, "2027-03-31T21:30:00Z");
        // Yıl sonu: 20:59Z = 23:59 (31 Aralık), 21:00Z = 00:00 (1 Ocak)
        fx.changeStatus(appId, "INTERVIEW", null, "2027-12-31T20:59:00Z");
        fx.changeStatus(appId, "INTERVIEW", null, "2027-12-31T21:00:00Z");

        month("2027-03-31", "2027-03-31").andExpect(jsonPath("$", hasSize(0)));
        month("2027-04-01", "2027-04-01")
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].time").value("00:30:00"));

        month("2027-12-31", "2027-12-31")
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].time").value("23:59:00"));
        month("2028-01-01", "2028-01-31")
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].date").value("2028-01-01"))
                .andExpect(jsonPath("$[0].time").value("00:00:00"));
        // Yıl geçişini kapsayan tek sorgu iki günü de içerir.
        month("2027-12-01", "2028-01-31").andExpect(jsonPath("$[?(@.type=='INTERVIEW')]", hasSize(2)));
    }

    @Test
    void manualEventCrudWithRelatedRecords() throws Exception {
        long jobId = fx.job("Umbrella", "DevOps", null, null);
        long contactId = fx.contact("Linus T", "Kernel");
        String create = """
                {"title":"Portfolio review","eventType":"PERSONAL","date":"2027-08-15","time":"14:30",
                 "description":"Fictional","jobPostingId":%d,"contactId":%d}
                """.formatted(jobId, contactId);
        String body = mockMvc.perform(post("/api/calendar/events").contentType("application/json").content(create))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.time").value("14:30:00"))
                .andReturn().getResponse().getContentAsString();
        long eventId = objectMapper.readTree(body).get("id").asLong();

        month("2027-08-01", "2027-08-31")
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].source").value("MANUAL"))
                .andExpect(jsonPath("$[0].manualEventId").value(eventId))
                .andExpect(jsonPath("$[0].link.type").value("JOB"));

        String update = """
                {"title":"Portfolio review v2","eventType":"LEARNING_DEADLINE","date":"2027-09-01","time":null,
                 "description":null,"jobPostingId":null,"contactId":%d}
                """.formatted(contactId);
        mockMvc.perform(put("/api/calendar/events/" + eventId).contentType("application/json").content(update))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2027-09-01"))
                .andExpect(jsonPath("$.jobPostingId").doesNotExist());
        month("2027-08-01", "2027-08-31").andExpect(jsonPath("$", hasSize(0)));
        month("2027-09-01", "2027-09-30")
                .andExpect(jsonPath("$[0].type").value("LEARNING_DEADLINE"))
                .andExpect(jsonPath("$[0].link.type").value("CONTACT"));

        mockMvc.perform(delete("/api/calendar/events/" + eventId)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/calendar/events/" + eventId)).andExpect(status().isNotFound());
    }

    @Test
    void validationAndFilters() throws Exception {
        mockMvc.perform(post("/api/calendar/events").contentType("application/json")
                        .content("{\"title\":\" \",\"eventType\":\"PERSONAL\",\"date\":\"2027-01-01\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/calendar/events").contentType("application/json")
                        .content("{\"title\":\"x\",\"eventType\":\"PERSONAL\",\"date\":\"2027-01-01\",\"jobPostingId\":999999}"))
                .andExpect(status().isBadRequest());
        month("2027-02-01", "2027-01-01").andExpect(status().isBadRequest());
        month("2027-01-01", "2029-01-01").andExpect(status().isBadRequest());

        fx.job("Acme", "Dev", "2027-04-04", null);
        fx.skill("Go", "IN_PROGRESS", "2027-04-05");
        mockMvc.perform(get("/api/calendar").param("from", "2027-04-01").param("to", "2027-04-30")
                        .param("types", "LEARNING_DEADLINE"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].type").value("LEARNING_DEADLINE"));
    }

    @Test
    @WithAnonymousUser
    void unauthenticatedAccessIsRejected() throws Exception {
        mockMvc.perform(get("/api/calendar").param("from", "2027-01-01").param("to", "2027-01-31"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/calendar/upcoming")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/calendar/events").contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized());
    }
}
