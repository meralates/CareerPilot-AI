package com.careerpilot.profile;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.IntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Profile, Education, WorkExperience, Certificate, Skill ve Project uçtan uca akışları.
 * İzole test veritabanına karşı çalışır (bkz. IntegrationTest / application-test.yml).
 */
@IntegrationTest
@WithMockUser(roles = "USER")
class ProfileModuleTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private static byte[] validPdfBytes;
    private static byte[] scannedLookingPdfBytes;

    @BeforeAll
    static void generatePdfFixtures() throws Exception {
        validPdfBytes = buildPdfWithText("John Doe — Software Engineer. 5 years of backend experience.");
        // Metin akışı olmayan, tek boş sayfalı bir PDF — "okunamayan/taranmış" senaryosunu temsil eder.
        scannedLookingPdfBytes = buildPdfWithText(null);
    }

    private static byte[] buildPdfWithText(String text) throws Exception {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            if (text != null) {
                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    content.beginText();
                    content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    content.newLineAtOffset(50, 700);
                    content.showText(text);
                    content.endText();
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            return out.toByteArray();
        }
    }

    @Test
    void profileIsAutoCreatedAndEditable() throws Exception {
        mockMvc.perform(get("/api/profile")).andExpect(status().isOk());

        mockMvc.perform(put("/api/profile")
                        .contentType("application/json")
                        .content("{\"fullName\":\"Ada Lovelace\",\"targetPosition\":\"Backend Engineer\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Ada Lovelace"))
                .andExpect(jsonPath("$.targetPosition").value("Backend Engineer"));
    }

    @Test
    void profileUpdateRejectsBlankName() throws Exception {
        mockMvc.perform(put("/api/profile").contentType("application/json").content("{\"fullName\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    /**
     * Regresyon testi: her test metodu, henüz hiçbir {@code UserProfile} satırı olmayan
     * temiz bir veritabanıyla başlar ({@code @Transactional} rollback sayesinde). Bu testte
     * ilk işlem bilerek bir GET liste çağrısıdır — tam olarak gerçek hatanın tetiklendiği
     * koşul: {@code ProfileService.getOrCreateProfile()} lazy INSERT yapar, ve çağıran servis
     * metodu {@code @Transactional(readOnly = true)} ise "cannot execute INSERT in a
     * read-only transaction" ile patlar (bkz. CHALLENGES.md #13). Etkilenen tüm servislerin
     * liste uç noktaları burada tek seferde doğrulanır.
     */
    @Test
    void listEndpointsSucceedOnFreshProfileWithoutExplicitCreation() throws Exception {
        mockMvc.perform(get("/api/education")).andExpect(status().isOk());
        mockMvc.perform(get("/api/work-experience")).andExpect(status().isOk());
        mockMvc.perform(get("/api/certificates")).andExpect(status().isOk());
        mockMvc.perform(get("/api/skills")).andExpect(status().isOk());
        mockMvc.perform(get("/api/projects")).andExpect(status().isOk());
        mockMvc.perform(get("/api/resumes")).andExpect(status().isOk());
        mockMvc.perform(get("/api/languages")).andExpect(status().isOk());
    }

    @Test
    void educationCrudWorksAndRejectsInvalidDateRange() throws Exception {
        String createBody = """
                {"institution":"MIT","degree":"BSc","fieldOfStudy":"Computer Science",
                 "startDate":"2018-09-01","endDate":"2022-06-01","description":"Undergrad"}
                """;
        String id = extractId(mockMvc.perform(post("/api/education")
                        .contentType("application/json")
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.institution").value("MIT"))
                .andReturn());

        mockMvc.perform(get("/api/education")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));

        String invalidRangeBody = """
                {"institution":"MIT","startDate":"2022-01-01","endDate":"2020-01-01"}
                """;
        mockMvc.perform(put("/api/education/" + id).contentType("application/json").content(invalidRangeBody))
                .andExpect(status().isBadRequest());

        mockMvc.perform(delete("/api/education/" + id)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/education")).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void workExperienceSupportsCurrentPosition() throws Exception {
        String body = """
                {"company":"Acme","title":"Intern","employmentType":"INTERNSHIP",
                 "startDate":"2024-06-01","current":true}
                """;
        mockMvc.perform(post("/api/work-experience").contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.current").value(true))
                .andExpect(jsonPath("$.endDate").doesNotExist());
    }

    @Test
    void certificateCrud() throws Exception {
        String body = """
                {"name":"AWS Certified Developer","issuingOrganization":"AWS","issueDate":"2024-01-01"}
                """;
        String id = extractId(mockMvc.perform(post("/api/certificates").contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andReturn());
        mockMvc.perform(delete("/api/certificates/" + id)).andExpect(status().isNoContent());
    }

    @Test
    void languageCrud() throws Exception {
        String body = """
                {"name":"English","proficiency":"FLUENT"}
                """;
        String id = extractId(mockMvc.perform(post("/api/languages").contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("English"))
                .andExpect(jsonPath("$.proficiency").value("FLUENT"))
                .andReturn());

        mockMvc.perform(get("/api/languages")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(put("/api/languages/" + id)
                        .contentType("application/json")
                        .content("{\"name\":\"English\",\"proficiency\":\"NATIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proficiency").value("NATIVE"));

        mockMvc.perform(delete("/api/languages/" + id)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/languages")).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void skillCreationIsUserControlledWithResourcesAndFiltering() throws Exception {
        String body = """
                {"name":"Spring Boot","category":"Framework","currentLevel":3,"targetLevel":5,
                 "learningStatus":"IN_PROGRESS","learningGoal":"Reach advanced level","targetDate":"2027-01-01",
                 "resources":[{"title":"Official docs","url":"https://spring.io","notes":"Reference"}]}
                """;
        mockMvc.perform(post("/api/skills").contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.currentLevel").value(3))
                .andExpect(jsonPath("$.resources", hasSize(1)));

        mockMvc.perform(get("/api/skills").param("category", "Framework"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/api/skills").param("category", "Nonexistent"))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void projectLinksToSkillsBidirectionally() throws Exception {
        String skillId = extractId(mockMvc.perform(post("/api/skills")
                        .contentType("application/json")
                        .content("""
                                {"name":"PostgreSQL","currentLevel":4,"targetLevel":5,"learningStatus":"COMPLETED"}
                                """))
                .andReturn());

        String projectBody = """
                {"name":"CareerPilot AI","status":"IN_PROGRESS","techStack":"Spring Boot, React",
                 "architectureNotes":"Modular monolith","responsibilities":"Full-stack development",
                 "relatedSkillIds":[%s]}
                """.formatted(skillId);
        mockMvc.perform(post("/api/projects").contentType("application/json").content(projectBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.relatedSkills", hasSize(1)))
                .andExpect(jsonPath("$.relatedSkills[0].name").value("PostgreSQL"));

        // Yetkinlik tarafında da ilişkili proje görünmeli (çift yönlü görünürlük).
        mockMvc.perform(get("/api/skills"))
                .andExpect(jsonPath("$[0].relatedProjects[0].name").value("CareerPilot AI"));
    }

    @Test
    void resumeManualEntrySupportsUnreadablePdfFallback() throws Exception {
        mockMvc.perform(post("/api/resumes/manual")
                        .contentType("application/json")
                        .content("{\"type\":\"MASTER\",\"extractedText\":\"Manually typed CV content.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.textExtracted").value(true))
                .andExpect(jsonPath("$.hasFile").value(false));
    }

    @Test
    void resumeUploadExtractsTextStoresFileAndIsDownloadable() throws Exception {
        MockMultipartFile file =
                new MockMultipartFile("file", "cv.pdf", "application/pdf", validPdfBytes);

        String response = mockMvc.perform(multipart("/api/resumes").file(file).param("type", "MASTER"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hasFile").value(true))
                .andExpect(jsonPath("$.textExtracted").value(true))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String id = objectMapper.readTree(response).get("id").asText();

        mockMvc.perform(get("/api/resumes/" + id + "/file")).andExpect(status().isOk());

        mockMvc.perform(delete("/api/resumes/" + id)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/resumes/" + id + "/file")).andExpect(status().isNotFound());
    }

    @Test
    void unreadablePdfIsFlaggedForManualEntryNotRejected() throws Exception {
        MockMultipartFile file =
                new MockMultipartFile("file", "scanned.pdf", "application/pdf", scannedLookingPdfBytes);

        mockMvc.perform(multipart("/api/resumes").file(file).param("type", "APPLICATION"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hasFile").value(true))
                .andExpect(jsonPath("$.textExtracted").value(false));
    }

    @Test
    void nonPdfUploadIsRejected() throws Exception {
        MockMultipartFile file =
                new MockMultipartFile("file", "resume.txt", "text/plain", "not a pdf".getBytes());

        mockMvc.perform(multipart("/api/resumes").file(file).param("type", "MASTER"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void masterAndApplicationResumesAreIndependentVersions() throws Exception {
        mockMvc.perform(post("/api/resumes/manual")
                        .contentType("application/json")
                        .content("{\"type\":\"MASTER\",\"extractedText\":\"Master CV v1\"}"))
                .andExpect(jsonPath("$.version").value(1));
        mockMvc.perform(post("/api/resumes/manual")
                        .contentType("application/json")
                        .content("{\"type\":\"MASTER\",\"extractedText\":\"Master CV v2\"}"))
                .andExpect(jsonPath("$.version").value(2));
        // Application CV, Master CV sürümlemesinden tamamen bağımsız kendi sayacına sahiptir.
        mockMvc.perform(post("/api/resumes/manual")
                        .contentType("application/json")
                        .content("{\"type\":\"APPLICATION\",\"extractedText\":\"Tailored for Acme\"}"))
                .andExpect(jsonPath("$.version").value(1));
    }

    private String extractId(org.springframework.test.web.servlet.MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }
}
