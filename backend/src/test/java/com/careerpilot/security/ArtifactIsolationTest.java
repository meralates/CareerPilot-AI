package com.careerpilot.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.IntegrationTest;
import com.careerpilot.ai.OpenRouterClient;
import com.careerpilot.ai.dto.AiCompletionResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Kullanıcı üretimi artefaktlar (CV dosyası, profil fotoğrafı, AI analizleri, roadmap) iki gerçek
 * kullanıcı + gerçek JWT ile birbirinden izole mi? AI istemcisi taklit edilir (gerçek çağrı yok).
 */
@IntegrationTest
class ArtifactIsolationTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4};
    private static final String PLAN = """
            { "months": [ { "monthIndex": 1, "objective": "Objective", "prioritySkills": [], "technicalSubtopics": [],
              "practicalTasks": [{ "description": "A task", "relatedSkillName": null, "relatedProjectName": null }],
              "suggestedPortfolioProjects": [], "completionCriteria": [], "skillGapRationale": "..." } ] }
            """;

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @MockitoBean private OpenRouterClient openRouterClient;

    private String alice;
    private String bob;

    @BeforeEach
    void users() throws Exception {
        alice = register("alice-art@example.test");
        bob = register("bob-art@example.test");
    }

    private String register(String email) throws Exception {
        String res = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"U\",\"lastName\":\"T\",\"email\":\"%s\",\"password\":\"Passw0rdOk\"}"
                                .formatted(email)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("token").asText();
    }

    private MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder b) {
        return b.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode json(String token, MockHttpServletRequestBuilder b) throws Exception {
        return objectMapper.readTree(mockMvc.perform(as(token, b)).andReturn().getResponse().getContentAsString());
    }

    private static byte[] pdf(String text) throws Exception {
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream c = new PDPageContentStream(doc, page)) {
                c.beginText();
                c.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                c.newLineAtOffset(50, 700);
                c.showText(text);
                c.endText();
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        }
    }

    @Test
    void resumeFilesAndTextAreNotReachableByAnotherUser() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "cv.pdf", "application/pdf", pdf("Alice private CV"));
        String res = mockMvc.perform(multipart("/api/resumes").file(file).param("type", "MASTER")
                        .header("Authorization", "Bearer " + alice))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(res).get("id").asLong();

        mockMvc.perform(as(alice, get("/api/resumes/" + id + "/file"))).andExpect(status().isOk());
        mockMvc.perform(as(bob, get("/api/resumes/" + id + "/file"))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, get("/api/resumes"))).andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(as(bob, put("/api/resumes/" + id + "/extracted-text")).content("{\"extractedText\":\"x\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(as(bob, delete("/api/resumes/" + id))).andExpect(status().isNotFound());
        mockMvc.perform(as(alice, get("/api/resumes"))).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void profilePhotoAndCvExportDoNotLeakAcrossUsers() throws Exception {
        mockMvc.perform(as(alice, put("/api/profile")).content("{\"fullName\":\"Alice Secretname\",\"targetPosition\":\"CTO\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(multipart("/api/profile/photo").file(new MockMultipartFile("file", "p.png", "image/png", PNG))
                        .header("Authorization", "Bearer " + alice))
                .andExpect(status().isOk());
        mockMvc.perform(as(alice, get("/api/profile/photo"))).andExpect(status().isOk());
        mockMvc.perform(as(bob, get("/api/profile/photo"))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, get("/api/profile"))).andExpect(jsonPath("$.hasPhoto").value(false));

        // Bob'un Word CV'si Alice'in verisini içermez, fotoğraf eklemeyi istese bile görsel gelmez
        byte[] bobDocx = mockMvc.perform(as(bob, post("/api/profile/export/cv")).content("{}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(bobDocx, java.nio.charset.StandardCharsets.ISO_8859_1)).doesNotContain("word/media/");

        // Bob kendi fotoğrafını silerse Alice'inki etkilenmez
        mockMvc.perform(as(bob, delete("/api/profile/photo")));
        mockMvc.perform(as(alice, get("/api/profile/photo"))).andExpect(status().isOk());
    }

    @Test
    void aiAnalysesAreOwnerScopedAndNeverServedFromAnotherUsersCache() throws Exception {
        long jobId = objectMapper.readTree(mockMvc.perform(as(alice, post("/api/jobs"))
                        .content("{\"company\":\"Acme\",\"position\":\"Dev\",\"fullText\":\"Java Spring\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asLong();
        long resumeId = objectMapper.readTree(mockMvc.perform(as(alice, post("/api/resumes/manual"))
                        .content("{\"type\":\"MASTER\",\"extractedText\":\"Alice CV\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asLong();
        for (String path : new String[] {"/analysis", "/cv-optimization?resumeId=" + resumeId, "/interview-preparation"}) {
            mockMvc.perform(as(bob, get("/api/jobs/" + jobId + path))).andExpect(status().isNotFound());
            mockMvc.perform(as(bob, post("/api/jobs/" + jobId + path))).andExpect(status().isNotFound());
        }
        mockMvc.perform(as(bob, get("/api/bulk-job-analysis/candidates"))).andExpect(jsonPath("$.length()").value(0));
        verify(openRouterClient, times(0)).complete(any());
    }

    @Test
    void roadmapsAreOwnerScopedAndCacheIsPerUser() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(PLAN, 400, 300, "test-model"));
        for (String token : new String[] {alice, bob}) {
            mockMvc.perform(as(token, put("/api/profile")).content("{\"fullName\":\"Same Name\",\"targetPosition\":\"Backend Engineer\"}"))
                    .andExpect(status().isOk());
            mockMvc.perform(as(token, post("/api/skills"))
                    .content("{\"name\":\"Kubernetes\",\"currentLevel\":2,\"targetLevel\":5,\"learningStatus\":\"IN_PROGRESS\",\"resources\":[]}"));
        }
        // Bob henüz üretmedi: Alice üretse bile Bob'un roadmap'i yok
        mockMvc.perform(as(bob, get("/api/roadmap"))).andExpect(status().isNotFound());
        JsonNode aliceMap = objectMapper.readTree(mockMvc.perform(as(alice, post("/api/roadmap")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        long aliceTaskId = aliceMap.at("/months/0/tasks/0/id").asLong();
        mockMvc.perform(as(bob, get("/api/roadmap"))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, patch("/api/roadmap/tasks/" + aliceTaskId + "/status")).content("{\"status\":\"DONE\"}"))
                .andExpect(status().isNotFound());

        // Birebir aynı profil girdisine rağmen Bob önbellekten Alice'in sonucunu almaz: AI ikinci kez çağrılır
        mockMvc.perform(as(bob, post("/api/roadmap"))).andExpect(status().isOk());
        verify(openRouterClient, times(2)).complete(any());
        mockMvc.perform(as(alice, get("/api/roadmap"))).andExpect(status().isOk());
    }

    @Test
    void missingOrMalformedResumeIdReturns400NotServerError() throws Exception {
        long jobId = objectMapper.readTree(mockMvc.perform(as(alice, post("/api/jobs"))
                        .content("{\"company\":\"Acme\",\"position\":\"Dev\",\"fullText\":\"Java\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(as(alice, get("/api/jobs/" + jobId + "/cv-optimization"))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Required parameter 'resumeId' is missing"));
        mockMvc.perform(as(alice, post("/api/jobs/" + jobId + "/cv-optimization"))).andExpect(status().isBadRequest());
        mockMvc.perform(as(alice, get("/api/jobs/" + jobId + "/cv-optimization?resumeId=abc")))
                .andExpect(status().isBadRequest());
        verify(openRouterClient, times(0)).complete(any());
    }
}
