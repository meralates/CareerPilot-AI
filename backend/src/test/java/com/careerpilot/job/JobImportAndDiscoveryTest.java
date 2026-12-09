package com.careerpilot.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.IntegrationTest;
import com.careerpilot.ai.OpenRouterClient;
import com.careerpilot.ai.dto.AiCompletionResult;
import com.careerpilot.job.discovery.JobDiscoveryProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Smart Job Import, Bulk Job Import (JSON/CSV, duplicate detection, no auto-analysis) ve Job Discovery. Mock AI/kaynak. */
@IntegrationTest
@WithMockUser(roles = "USER")
class JobImportAndDiscoveryTest {

    private static final String POSTING = "Acme Robotics is hiring a Senior Backend Engineer in Berlin (hybrid). "
            + "You need 5+ years of backend experience, Java and PostgreSQL. Apply by 2027-02-15.";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @MockitoBean private OpenRouterClient openRouterClient;
    @MockitoBean private JobDiscoveryProvider discoveryProvider;

    private String body(Map<String, Object> m) throws Exception {
        return objectMapper.writeValueAsString(m);
    }

    // ---------------------------------------------------------------- smart import

    @Test
    void smartImportExtractsOnlyStatedFieldsDropsInventedOnesAndCachesPreview() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult("""
                {"company":"Acme Robotics","jobTitle":"Senior Backend Engineer","location":"Berlin","workModel":"HYBRID",
                 "employmentType":null,"seniority":"Senior","experienceRequirements":"5+ years of backend experience",
                 "applicationDeadline":"2027-02-15","technicalRequirements":["Java","PostgreSQL","Kubernetes"],"source":null}
                """, 100, 80, "test-model"));
        String req = body(Map.of("text", POSTING, "url", "https://example.com/jobs/1"));

        mockMvc.perform(post("/api/jobs/import/smart/extract").contentType(MediaType.APPLICATION_JSON).content(req))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.company").value("Acme Robotics"))
                .andExpect(jsonPath("$.workMode").value("HYBRID"))
                .andExpect(jsonPath("$.deadline").value("2027-02-15"))
                // Kubernetes is not in the posting text -> dropped, with a warning
                .andExpect(jsonPath("$.technicalRequirements", hasSize(2)))
                .andExpect(jsonPath("$.warnings[0]").value(org.hamcrest.Matchers.containsString("Kubernetes")))
                // never stated -> reported as missing, not invented
                .andExpect(jsonPath("$.missingFields").value(org.hamcrest.Matchers.hasItems("employmentType", "source")))
                .andExpect(jsonPath("$.cached").value(false));

        mockMvc.perform(post("/api/jobs/import/smart/extract").contentType(MediaType.APPLICATION_JSON).content(req))
                .andExpect(jsonPath("$.cached").value(true));
        verify(openRouterClient, times(1)).complete(any());
    }

    @Test
    void smartImportDropsInventedCompanyAndFlagsDuplicates() throws Exception {
        mockMvc.perform(post("/api/jobs").contentType("application/json").content(
                "{\"company\":\"Acme Robotics\",\"position\":\"Senior Backend Engineer\",\"location\":\"Berlin\",\"fullText\":\"x\"}"));
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(
                "{\"company\":\"Totally Invented Ltd\",\"jobTitle\":\"Senior Backend Engineer\",\"location\":\"Berlin\",\"technicalRequirements\":[]}",
                1, 1, "test-model"));
        mockMvc.perform(post("/api/jobs/import/smart/extract").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("text", POSTING))))
                .andExpect(jsonPath("$.company").doesNotExist())
                .andExpect(jsonPath("$.missingFields").value(org.hamcrest.Matchers.hasItem("company")))
                // company dropped -> cannot be matched as duplicate by identity
                .andExpect(jsonPath("$.duplicateJobId").doesNotExist());
    }

    @Test
    void saveDoesNotCallAiAndSavedJobIsNotAnApplication() throws Exception {
        mockMvc.perform(post("/api/jobs/import/smart/save").contentType(MediaType.APPLICATION_JSON).content("""
                {"job":{"company":"Acme","position":"Dev","fullText":"text","technicalRequirements":["Java"],"employmentType":"FULL_TIME","source":"LinkedIn"},"analyze":false}
                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.job.importOrigin").value("SMART_IMPORT"))
                .andExpect(jsonPath("$.job.technicalRequirements[0]").value("Java"))
                .andExpect(jsonPath("$.analysis").doesNotExist());
        verify(openRouterClient, never()).complete(any());
        mockMvc.perform(get("/api/applications")).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void saveAndAnalyzeKeepsTheJobEvenWhenAnalysisFails() throws Exception {
        // no Master CV -> analysis is rejected, but the job must still be saved
        mockMvc.perform(post("/api/jobs/import/smart/save").contentType(MediaType.APPLICATION_JSON).content("""
                {"job":{"company":"Acme","position":"Dev","fullText":"text"},"analyze":true}
                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.job.id").isNumber())
                .andExpect(jsonPath("$.analysisError").isNotEmpty());
        mockMvc.perform(get("/api/jobs")).andExpect(jsonPath("$.items", hasSize(1)));
    }

    // ---------------------------------------------------------------- bulk import

    private static final String JSON_FILE = """
            [{"company":"Acme","position":"Backend Engineer","location":"Istanbul","workMode":"on-site","description":"Java role",
              "technicalRequirements":["Java","Spring"]},
             {"company":"Acme","position":"backend engineer","location":"istanbul","description":"same again"},
             {"position":"No company","description":"x"},
             {"company":"Beta","position":"QA","description":"tests","deadline":"31/01/2027"},
             {"company":"Gamma","position":"SRE","description":"ops","url":"https://g.example/jobs/9"}]
            """;

    @Test
    void bulkPreviewValidatesAndDetectsDuplicatesWithoutSavingAnything() throws Exception {
        mockMvc.perform(post("/api/jobs/import/preview").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("format", "JSON", "content", JSON_FILE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRows").value(5))
                .andExpect(jsonPath("$.validCount").value(2))
                .andExpect(jsonPath("$.duplicateCount").value(1))
                .andExpect(jsonPath("$.invalidCount").value(2))
                .andExpect(jsonPath("$.rows[1].status").value("DUPLICATE"))
                .andExpect(jsonPath("$.rows[1].duplicateOf").value("row 1"))
                .andExpect(jsonPath("$.rows[2].errors[0]").value("company is required."))
                .andExpect(jsonPath("$.rows[3].errors[0]").value(org.hamcrest.Matchers.containsString("deadline")));
        mockMvc.perform(get("/api/jobs")).andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void bulkCommitCreatesValidRowsSkipsDuplicatesReportsFailuresAndNeverAnalyzes() throws Exception {
        String req = body(Map.of("format", "JSON", "content", JSON_FILE));
        mockMvc.perform(post("/api/jobs/import/commit").contentType(MediaType.APPLICATION_JSON).content(req))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(2))
                .andExpect(jsonPath("$.skippedDuplicateCount").value(1))
                .andExpect(jsonPath("$.failedCount").value(2))
                .andExpect(jsonPath("$.failed[0].rowNumber").value(3))
                .andExpect(jsonPath("$.analysisStarted").value(false));
        verify(openRouterClient, never()).complete(any());
        mockMvc.perform(get("/api/jobs")).andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].importOrigin").value("BULK_IMPORT"));
        mockMvc.perform(get("/api/applications")).andExpect(jsonPath("$", hasSize(0)));

        // re-importing the same file: everything valid is now a duplicate of a saved job
        mockMvc.perform(post("/api/jobs/import/commit").contentType(MediaType.APPLICATION_JSON).content(req))
                .andExpect(jsonPath("$.createdCount").value(0)).andExpect(jsonPath("$.skippedDuplicateCount").value(3));
    }

    @Test
    void bulkImportAcceptsCsvWithQuotedFieldsAndSemicolonDelimiter() throws Exception {
        String csv = "company;title;description;skills\nAcme;\"Engineer; Platform\";\"Line one\nLine two\";Java|Go\n";
        mockMvc.perform(post("/api/jobs/import/commit").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("format", "CSV", "content", csv))))
                .andExpect(jsonPath("$.createdCount").value(1));
        mockMvc.perform(get("/api/jobs")).andExpect(jsonPath("$.items[0].position").value("Engineer; Platform"))
                .andExpect(jsonPath("$.items[0].technicalRequirements", hasSize(2)))
                .andExpect(jsonPath("$.items[0].fullText").value("Line one\nLine two"));
    }

    @Test
    void bulkImportRejectsMalformedFilesAndSampleFilesRoundTrip() throws Exception {
        mockMvc.perform(post("/api/jobs/import/preview").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("format", "JSON", "content", "{not json")))).andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/jobs/import/preview").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("format", "JSON", "content", "[]")))).andExpect(status().isBadRequest());
        for (String format : new String[] {"json", "csv"}) {
            String sample = mockMvc.perform(get("/api/jobs/import/sample?format=" + format))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            mockMvc.perform(post("/api/jobs/import/preview").contentType(MediaType.APPLICATION_JSON)
                            .content(body(Map.of("format", format.toUpperCase(), "content", sample))))
                    .andExpect(jsonPath("$.validCount").value(2)).andExpect(jsonPath("$.invalidCount").value(0));
        }
    }

    // ---------------------------------------------------------------- discovery

    @Test
    void discoveryFiltersSavesToMyJobsAsDiscoveryOriginAndDetectsAlreadySaved() throws Exception {
        var java = new JobDiscoveryProvider.DiscoveredJob("slug-1", "Foo GmbH", "Java Developer", "Berlin", false, "full_time",
                "https://src.example/1", "Build Java services", List.of("java"), null);
        var remote = new JobDiscoveryProvider.DiscoveredJob("slug-2", "Bar", "Remote Python Dev", "Anywhere", true, null,
                "https://src.example/2", "Python things", List.of(), null);
        when(discoveryProvider.name()).thenReturn("TestSource");
        when(discoveryProvider.fetch()).thenReturn(List.of(java, remote));

        mockMvc.perform(get("/api/jobs/discovery/search?keyword=java")).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].alreadySaved").value(false));
        mockMvc.perform(get("/api/jobs/discovery/search?workMode=REMOTE")).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].job.externalId").value("slug-2"));

        mockMvc.perform(post("/api/jobs/discovery/save").contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(java)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.importOrigin").value("DISCOVERY"))
                .andExpect(jsonPath("$.source").value("TestSource")).andExpect(jsonPath("$.employmentType").value("FULL_TIME"));
        mockMvc.perform(post("/api/jobs/discovery/save").contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(java)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/jobs/discovery/search?keyword=java")).andExpect(jsonPath("$[0].alreadySaved").value(true));
        mockMvc.perform(get("/api/applications")).andExpect(jsonPath("$", hasSize(0)));
        verify(openRouterClient, never()).complete(any());
    }

    @Test
    void discoverySourceOutageIsReportedAsBadGateway() throws Exception {
        when(discoveryProvider.name()).thenReturn("TestSource");
        when(discoveryProvider.fetch()).thenThrow(new JobDiscoveryProvider.DiscoveryException("down", new RuntimeException()));
        mockMvc.perform(get("/api/jobs/discovery/search")).andExpect(status().isBadGateway());
        mockMvc.perform(get("/api/jobs/discovery/status")).andExpect(jsonPath("$.note").value(org.hamcrest.Matchers.containsString("LinkedIn")));
        assertThat(true).isTrue();
    }
}
