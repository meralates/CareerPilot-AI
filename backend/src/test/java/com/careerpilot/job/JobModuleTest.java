package com.careerpilot.job;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
class JobModuleTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void jobPostingCrudAndSearch() throws Exception {
        String body = """
                {"company":"Globex","position":"Backend Engineer","seniority":"Mid",
                 "location":"Remote","workMode":"REMOTE","fullText":"We are hiring...",
                 "deadline":"2027-01-15"}
                """;
        mockMvc.perform(post("/api/jobs").contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.company").value("Globex"));

        mockMvc.perform(get("/api/jobs").param("search", "globex"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)));

        mockMvc.perform(get("/api/jobs").param("search", "nomatch"))
                .andExpect(jsonPath("$.items", hasSize(0)));
    }

    /**
     * Regresyon testi: {@code search} parametresi hiç gönderilmediğinde (Java {@code null})
     * JPQL'deki {@code LOWER(CONCAT('%', :search, '%'))} ifadesi PostgreSQL JDBC sürücüsünün
     * parametre tipini çıkaramamasına yol açıp {@code function lower(bytea) does not exist}
     * ile patlıyordu (bkz. CHALLENGES.md #14). {@code JobPostingRepository}'de
     * {@code CAST(:search AS string)} ile düzeltildi; bu test arama kutusu boşken ilk
     * listeleme ekranının (varsayılan yükleme) 500 değil 200 döndüğünü doğrular.
     */
    @Test
    void searchWithoutAnyQueryParametersDoesNotFail() throws Exception {
        createJobPosting("Wayne Enterprises", "Security Engineer");

        mockMvc.perform(get("/api/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)));
    }

    @Test
    void applicationStatusHistoryIsAppendOnlyAndTransitionsAreUnrestricted() throws Exception {
        Long jobId = createJobPosting("Initech", "QA Engineer");

        String createBody = """
                {"jobPostingId":%d,"source":"LINKEDIN","status":"SAVED"}
                """.formatted(jobId);
        MvcResult created = mockMvc.perform(post("/api/applications")
                        .contentType("application/json")
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SAVED"))
                .andExpect(jsonPath("$.statusHistory", hasSize(1)))
                .andReturn();
        String applicationId =
                objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();

        // Zorunlu sıra yok: doğrudan SAVED -> INTERVIEW -> ASSESSMENT gibi "geri" bir sıçrama da geçerli.
        mockMvc.perform(patch("/api/applications/" + applicationId + "/status")
                        .contentType("application/json")
                        .content("{\"status\":\"INTERVIEW\",\"notes\":\"Onsite round\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INTERVIEW"))
                .andExpect(jsonPath("$.statusHistory", hasSize(2)))
                // Planlanan zaman verilmediği için mülakat tarihi YOK (event_at kayıt anıdır, mülakat zamanı değil).
                .andExpect(jsonPath("$.interviewDates", hasSize(0)));

        mockMvc.perform(patch("/api/applications/" + applicationId + "/status")
                        .contentType("application/json")
                        .content("{\"status\":\"ASSESSMENT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusHistory", hasSize(3)));
    }

    @Test
    void firstResponseDateIsDerivedNotStoredDirectly() throws Exception {
        Long jobId = createJobPosting("Umbrella Corp", "DevOps Engineer");
        MvcResult created = mockMvc.perform(post("/api/applications")
                        .contentType("application/json")
                        .content("""
                                {"jobPostingId":%d,"source":"CAREER_SITE","status":"APPLIED"}
                                """.formatted(jobId)))
                .andReturn();
        String applicationId =
                objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(get("/api/applications/" + applicationId)).andExpect(jsonPath("$.firstResponseAt").doesNotExist());

        // Kullanıcının kendi durum güncellemesi (varsayılan USER_UPDATE) şirket geri dönüşü SAYILMAZ.
        mockMvc.perform(patch("/api/applications/" + applicationId + "/status")
                        .contentType("application/json")
                        .content("{\"status\":\"REJECTED\"}"))
                .andExpect(jsonPath("$.firstResponseAt").doesNotExist());

        // Yalnızca açıkça COMPANY_RESPONSE olarak işaretlenen kayıt geri dönüştür.
        mockMvc.perform(patch("/api/applications/" + applicationId + "/status")
                        .contentType("application/json")
                        .content("{\"status\":\"REJECTED\",\"responseSource\":\"COMPANY_RESPONSE\"}"))
                .andExpect(jsonPath("$.firstResponseAt").exists());
    }

    @Test
    void invalidApplicationReferencesAreRejected() throws Exception {
        Long jobId = createJobPosting("Soylent Corp", "Data Engineer");
        mockMvc.perform(post("/api/applications")
                        .contentType("application/json")
                        .content("""
                                {"jobPostingId":%d,"resumeId":999999,"source":"OTHER","status":"SAVED"}
                                """.formatted(jobId)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void creatingApplicationForMissingJobPostingReturns404() throws Exception {
        mockMvc.perform(post("/api/applications")
                        .contentType("application/json")
                        .content("{\"jobPostingId\":999999,\"source\":\"OTHER\",\"status\":\"SAVED\"}"))
                .andExpect(status().isNotFound());
    }

    private Long createJobPosting(String company, String position) throws Exception {
        String body = """
                {"company":"%s","position":"%s","fullText":"Job description text."}
                """.formatted(company, position);
        MvcResult result = mockMvc.perform(post("/api/jobs").contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }
}
