package com.careerpilot.analysis.opportunity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.IntegrationTest;
import com.careerpilot.ai.OpenRouterClient;
import com.careerpilot.ai.dto.AiCompletionResult;
import com.careerpilot.job.fetch.JobPageFetcher;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Sprint 7 Final Quality & UX Fix kabul senaryoları (kurgusal veri, mock AI; gerçek OpenRouter çağrısı YOK):
 * tek giriş alanı, teknoloji eşleştirme sıkılığı, alternatif gereksinimler, karar özeti, tutarlılık ve eski analizler.
 */
@IntegrationTest
class OpportunityQualityFixTest {

    static final String JOB_TEXT = "Globex Labs is hiring a Backend Engineer in Berlin. You will build services and APIs, work with the team "
            + "on reliable delivery and keep the platform healthy. Requirements are listed below. Apply by 2027-03-01 via the careers page.";

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired OpportunityAnalysisRepository opportunityRepository;
    @MockitoBean OpenRouterClient openRouterClient;
    @MockitoBean JobPageFetcher fetcher;

    // ------------------------------------------------------------------------------------------- 1. Smart input

    @Test
    void longLinkedInUrlGivesTheAccessMessageWithoutFetchingOrCallingAi() throws Exception {
        String token = user("li1", "Backend developer. Built Java services.");
        String longUrl = "https://www.linkedin.com/jobs/view/123456789/?" + "trackingId=abcdefghij&refId=" + "x".repeat(1200) + "&trk=public_jobs";
        mockMvc.perform(as(token, post("/api/opportunities/analyze")).content(input(longUrl)))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.message").value("LinkedIn restricts automated access to job postings. "
                        + "Please paste the job description below to continue."));
        verify(fetcher, never()).fetch(any());
        verify(openRouterClient, never()).complete(any());
    }

    @Test
    void pastingTheDescriptionIntoTheSameFieldAnalyzesIt() throws Exception {
        String token = user("li2", "Backend developer. Built Java services with Spring Boot.");
        when(openRouterClient.complete(any())).thenReturn(ai(req("SKILL", "Java", "MANDATORY", "MET", null, "has it"), ""));
        mockMvc.perform(as(token, post("/api/opportunities/analyze")).content(input(JOB_TEXT + " Java is required.")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.job.company").value("Globex Labs"));
        verify(fetcher, never()).fetch(any());
    }

    @Test
    void aSingleLinkIsDetectedAndTrackingParametersAreRemovedBeforeFetching() throws Exception {
        String token = user("li3", "Backend developer. Built Java services.");
        when(fetcher.fetch(any())).thenReturn(new JobPageFetcher.FetchedPage("https://jobs.example.com/view/9?jobId=42", JOB_TEXT + " Java required."));
        when(openRouterClient.complete(any())).thenReturn(ai(req("SKILL", "Java", "MANDATORY", "MET", null, "has it"), ""));
        mockMvc.perform(as(token, post("/api/opportunities/analyze"))
                        .content(input("https://jobs.example.com/view/9?utm_source=x&jobId=42&fbclid=abc&trk=z#apply")))
                .andExpect(status().isOk());
        verify(fetcher, times(1)).fetch(eq("https://jobs.example.com/view/9?jobId=42"));
    }

    @Test
    void validationErrorsAreFieldSpecificNotGeneric() throws Exception {
        String token = user("li4", "Backend developer.");
        mockMvc.perform(as(token, post("/api/opportunities/analyze")).content(input("https://jobs.example.com/" + "a".repeat(31000))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("too long")))
                .andExpect(jsonPath("$.message").value(not(containsString("invalid fields"))));
    }

    // ------------------------------------------------------------------------------------------- 2. Accuracy

    @Test
    void reactNativeIsNeverAutomaticallyMetForReactWeb() throws Exception {
        String token = user("acc1", "Mobile developer. Built apps with React Native and TypeScript for two years.");
        when(openRouterClient.complete(any())).thenReturn(ai(req("SKILL", "React", "MANDATORY", "MET", null, "React Native apps"), ""));
        mockMvc.perform(as(token, post("/api/opportunities/analyze")).content(input(JOB_TEXT + " React is required.")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compatibility.requirements[?(@.name=='React')].matchStatus").value(hasItem("PARTIAL")))
                .andExpect(jsonPath("$.compatibility.requirements[?(@.name=='React')].evidenceBasis").value(hasItem("RELATED")))
                .andExpect(jsonPath("$.compatibility.requirements[?(@.name=='React')].userEvidence", hasItem(containsString("Related experience only"))))
                .andExpect(jsonPath("$.compatibility.technicalScore").value(50.0));
    }

    @Test
    void rabbitMqExperienceIsNotKafkaExperience() throws Exception {
        String token = user("acc2", "Backend developer. Built event processing with RabbitMQ and Java.");
        when(openRouterClient.complete(any())).thenReturn(ai(req("SKILL", "Kafka", "MANDATORY", "MET", null, "RabbitMQ"), ""));
        mockMvc.perform(as(token, post("/api/opportunities/analyze")).content(input(JOB_TEXT + " Kafka experience required.")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compatibility.requirements[?(@.name=='Kafka')].matchStatus").value(hasItem("PARTIAL")))
                .andExpect(jsonPath("$.compatibility.requirements[?(@.name=='Kafka')].userEvidence", hasItem(containsString("RabbitMQ"))));
    }

    @Test
    void aMetClaimWithNoEvidenceAtAllBecomesMissing() throws Exception {
        String token = user("acc3", "Backend developer. Built Java services.");
        when(openRouterClient.complete(any())).thenReturn(ai(req("SKILL", "Kubernetes", "MANDATORY", "MET", null, "claimed"), ""));
        mockMvc.perform(as(token, post("/api/opportunities/analyze")).content(input(JOB_TEXT + " Kubernetes required.")))
                .andExpect(jsonPath("$.compatibility.requirements[?(@.name=='Kubernetes')].matchStatus").value(hasItem("MISSING")))
                .andExpect(jsonPath("$.compatibility.requirements[?(@.name=='Kubernetes')].evidenceBasis").value(hasItem("NONE")));
    }

    @Test
    void dockerOrKubernetesIsSatisfiedByDockerAndDoesNotCostPoints() throws Exception {
        String token = user("alt1", "Backend developer. Containerised Java services with Docker and Docker Compose.");
        when(openRouterClient.complete(any())).thenReturn(ai(
                req("SKILL", "Docker", "MANDATORY", "MET", "container-platform", "Docker") + ","
                        + req("SKILL", "Kubernetes", "MANDATORY", "MISSING", "container-platform", null), ""));
        mockMvc.perform(as(token, post("/api/opportunities/analyze")).content(input(JOB_TEXT + " Knowledge of Docker, Kubernetes, and/or OpenShift.")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compatibility.technicalScore").value(100.0))
                // OpenShift is named in the same "and/or" list but was missed by the AI: it joins the alternative group
                .andExpect(jsonPath("$.compatibility.requirements[*].name", hasItem("OpenShift")))
                .andExpect(jsonPath("$.compatibility.requirements[?(@.name=='OpenShift')].coveredByAlternative").value(hasItem(true)))
                .andExpect(jsonPath("$.compatibility.requirements[?(@.name=='Kubernetes')].coveredByAlternative").value(hasItem(true)))
                .andExpect(jsonPath("$.compatibility.requirements[?(@.name=='Docker')].coveredByAlternative").value(hasItem(false)))
                // the alternatives count as one mandatory unit, and it is met
                .andExpect(jsonPath("$.decision.mandatory.total").value(1))
                .andExpect(jsonPath("$.decision.mandatory.met").value(1))
                .andExpect(jsonPath("$.decision.mandatory.missing").value(0))
                // no learning goal is suggested for the alternative that Docker already covers
                .andExpect(jsonPath("$.nextActions[*].skill", not(hasItem("Kubernetes"))));
    }

    @Test
    void javaAndSpringBootAreBothEvaluatedIndependently() throws Exception {
        String token = user("alt2", "Backend developer. Built Java services.");
        when(openRouterClient.complete(any())).thenReturn(ai(
                req("SKILL", "Java", "MANDATORY", "MET", null, "Java services") + ","
                        + req("SKILL", "Spring Boot", "MANDATORY", "MISSING", null, null), ""));
        mockMvc.perform(as(token, post("/api/opportunities/analyze")).content(input(JOB_TEXT + " Java and Spring Boot required.")))
                .andExpect(jsonPath("$.compatibility.technicalScore").value(50.0))
                .andExpect(jsonPath("$.decision.mandatory.total").value(2));
    }

    @Test
    void aTechnologyNamedInThePostingButMissedByTheAiIsNotLost() throws Exception {
        String token = user("acc4", "Backend developer. Built REST API services in Java.");
        when(openRouterClient.complete(any())).thenReturn(ai(req("SKILL", "Java", "MANDATORY", "MET", null, "Java"), ""));
        mockMvc.perform(as(token, post("/api/opportunities/analyze")).content(input(JOB_TEXT + " Java and REST API design are required.")))
                .andExpect(jsonPath("$.compatibility.requirements[*].name", hasItem("REST API")))
                .andExpect(jsonPath("$.warnings[*]", hasItem(containsString("REST API"))));
    }

    @Test
    void theSameRequirementUnderTwoNamesIsScoredOnce() throws Exception {
        String token = user("acc5", "Backend developer. Built REST API services in Java.");
        when(openRouterClient.complete(any())).thenReturn(ai(
                req("SKILL", "REST API", "MANDATORY", "MET", null, "REST API services") + ","
                        + req("SKILL", "RESTful web services", "PREFERRED", "MET", null, "REST API services"), ""));
        String json = mockMvc.perform(as(token, post("/api/opportunities/analyze")).content(input(JOB_TEXT + " REST API required.")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long restCount = 0;
        for (var r : objectMapper.readTree(json).at("/compatibility/requirements")) {
            if (r.get("name").asText().startsWith("REST")) {
                restCount++;
            }
        }
        assertThat(restCount).isEqualTo(1);
    }

    // ------------------------------------------------------------------------------------------- 3. Decision summary

    @Test
    void aSevenYearMandatoryExperienceRequirementIsLowPriorityForANewGraduate() throws Exception {
        String token = user("dec1", "Recent graduate. Built Java and Spring Boot projects at university.");
        when(openRouterClient.complete(any())).thenReturn(ai(
                req("SKILL", "Java", "MANDATORY", "MET", null, "Java projects") + ","
                        + req("SKILL", "Spring Boot", "MANDATORY", "MET", null, "Spring Boot projects") + ","
                        + "{\"category\":\"EXPERIENCE\",\"name\":\"7+ years of backend experience\",\"description\":\"At least 7 years\","
                        + "\"importance\":\"MANDATORY\",\"minimumLevel\":\"7 years\",\"sourceEvidence\":\"7+ years\",\"matchStatus\":\"MET\",\"userEvidence\":\"projects\"}", ""));
        mockMvc.perform(as(token, post("/api/opportunities/analyze")).content(input(JOB_TEXT + " 7+ years of backend experience, Java and Spring Boot.")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compatibility.experienceEligibility").value("MISSING"))
                .andExpect(jsonPath("$.decision.recommendation").value("LOW_PRIORITY"))
                .andExpect(jsonPath("$.decision.label").value("Low Priority"))
                .andExpect(jsonPath("$.decision.concerns[*]", hasItem(containsString("7+ years"))));
    }

    @Test
    void aStrongTechnicalMatchWithNoBlockersIsAStrongMatch() throws Exception {
        String token = user("dec2", "Backend developer. Built Java and Spring Boot services.");
        workExperience(token, "Backend Developer", "Acme", "2018-01-01", "2024-01-01");
        when(openRouterClient.complete(any())).thenReturn(ai(
                req("SKILL", "Java", "MANDATORY", "MET", null, "Java services") + ","
                        + req("SKILL", "Spring Boot", "MANDATORY", "MET", null, "Spring Boot services"), ""));
        mockMvc.perform(as(token, post("/api/opportunities/analyze")).content(input(JOB_TEXT + " Java and Spring Boot required.")))
                .andExpect(jsonPath("$.decision.recommendation").value("STRONG_MATCH"))
                .andExpect(jsonPath("$.decision.strengths[*]", hasItem("Java")))
                .andExpect(jsonPath("$.decision.reason").value(not(containsString("hire"))));
    }

    // ------------------------------------------------------------------------------------------- 4. Consistency / CV guard

    @Test
    void unsupportedCvClaimsAndUnrelatedTechnologyActionsAreBlocked() throws Exception {
        String token = user("cv1", "Mobile developer. Internship: built React Native screens and a small Java API.");
        String extra = """
                ,"assessment":"Senior React developer.",
                 "cvStrategy":{"currentCvFocus":"Mobile","targetFocus":"Web","needsTailoredCv":true,
                   "recommendation":"Lead with your React Native work and your Java API.",
                   "experiencesToHighlight":[],
                   "professionalSummary":{"current":null,"suggested":"Senior React web engineer building scalable microservices.","rationale":"r","evidence":"built React Native screens"},
                   "technicalSkillsChanges":[],"wordingExamples":[]},
                 "projects":[],
                 "nextActions":[{"priority":"HIGH","type":"OTHER","text":"Learn Kafka for event streaming.","skill":null},
                                {"priority":"MEDIUM","type":"REVISE_CV","text":"Reorder your CV to lead with the React Native work.","skill":null}]""";
        when(openRouterClient.complete(any())).thenReturn(ai(req("SKILL", "React", "MANDATORY", "PARTIAL", null, "React Native"), extra));
        String json = mockMvc.perform(as(token, post("/api/opportunities/analyze")).content(input(JOB_TEXT + " React is required.")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var node = objectMapper.readTree(json);
        assertThat(node.at("/cvStrategy/professionalSummary").isNull() || node.at("/cvStrategy/professionalSummary").isMissingNode()).isTrue();
        assertThat(json).doesNotContain("Learn Kafka").doesNotContain("scalable microservices");
        assertThat(json).contains("Reorder your CV to lead with the React Native work.");
        assertThat(node.get("assessment").isNull()).isTrue(); // "Senior React developer" is not supported by the profile
    }

    // ------------------------------------------------------------------------------------------- 4b. Career recommendations

    @Test
    void anAlternativeCoveredByDockerIsNeverAnAggregateCareerGapAndAnUnratedSkillIsNotZero() throws Exception {
        String token = user("rec1", "Backend developer. Containerised Java services with Docker.");
        String reqs = req("SKILL", "Docker", "MANDATORY", "MET", "containers", "Docker") + ","
                + req("SKILL", "Kubernetes", "MANDATORY", "MISSING", "containers", null) + ","
                + req("SKILL", "Terraform", "MANDATORY", "MISSING", null, null);
        when(openRouterClient.complete(any())).thenReturn(titled(ai(reqs, ""), "Backend Engineer A"),
                titled(ai(reqs, ""), "Backend Engineer B"), titled(ai(reqs, ""), "Backend Engineer C"));
        for (int i = 1; i <= 3; i++) {
            mockMvc.perform(as(token, post("/api/opportunities/analyze")).content(input(JOB_TEXT + " Variant " + i
                    + ". Docker, Kubernetes and Terraform are required.")));
        }
        mockMvc.perform(as(token, get("/api/insights/recommendations")))
                .andExpect(jsonPath("$.scope.currentAnalyses").value(3))
                .andExpect(jsonPath("$.recurringGaps[*].name", hasItem("Terraform")))
                .andExpect(jsonPath("$.recurringGaps[*].name", not(hasItem("Kubernetes"))))
                .andExpect(jsonPath("$.frequentlyUnmetMandatory[*].name", not(hasItem("Kubernetes"))))
                .andExpect(jsonPath("$.learningPriorities[*].name", not(hasItem("Kubernetes"))))
                .andExpect(jsonPath("$.recurringGaps[?(@.name=='Terraform')].userLevel").value(hasItem(org.hamcrest.Matchers.nullValue())));
    }

    // ------------------------------------------------------------------------------------------- 5. Old analyses

    @Test
    void anAnalysisFromEarlierRulesIsKeptFlaggedAndNeverSilentlyReanalyzed() throws Exception {
        String token = user("old1", "Backend developer. Built Java services.");
        when(openRouterClient.complete(any())).thenReturn(ai(req("SKILL", "Java", "MANDATORY", "MET", null, "Java services"), ""));
        String first = mockMvc.perform(as(token, post("/api/opportunities/analyze")).content(input(JOB_TEXT + " Java required.")))
                .andExpect(jsonPath("$.meta.rulesOutdated").value(false)).andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(first).at("/job/id").asLong();
        // pretend it was produced by the previous prompt version
        var row = opportunityRepository.findAll().stream().filter(r -> r.getJobPostingId() == id).findFirst().orElseThrow();
        row.setPromptVersion("v1");
        opportunityRepository.saveAndFlush(row);

        mockMvc.perform(as(token, get("/api/opportunities/" + id))).andExpect(jsonPath("$.meta.rulesOutdated").value(true));
        mockMvc.perform(as(token, post("/api/opportunities/analyze")).content(input(JOB_TEXT + " Java required.")))
                .andExpect(jsonPath("$.meta.cached").value(true)).andExpect(jsonPath("$.meta.rulesOutdated").value(true));
        verify(openRouterClient, times(1)).complete(any()); // only the first analysis called the AI
    }

    // ------------------------------------------------------------------------------------------- helpers

    private String user(String tag, String cv) throws Exception {
        String res = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"U\",\"lastName\":\"T\",\"email\":\"%s-q@example.test\",\"password\":\"Passw0rdOk\"}".formatted(tag)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(res).get("token").asText();
        mockMvc.perform(as(token, post("/api/resumes/manual")).content(
                "{\"type\":\"MASTER\",\"extractedText\":" + objectMapper.writeValueAsString(cv) + "}")).andExpect(status().isCreated());
        return token;
    }

    private void workExperience(String token, String title, String company, String start, String end) throws Exception {
        mockMvc.perform(as(token, post("/api/work-experience")).content(
                "{\"title\":\"%s\",\"company\":\"%s\",\"employmentType\":\"FULL_TIME\",\"startDate\":\"%s\",\"endDate\":\"%s\",\"current\":false}"
                        .formatted(title, company, start, end))).andExpect(status().isCreated());
    }

    private static MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder b) {
        return b.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }

    private String input(String value) throws Exception {
        return "{\"input\":" + objectMapper.writeValueAsString(value) + ",\"force\":false}";
    }

    private static String req(String cat, String name, String importance, String match, String group, String evidence) {
        return "{\"category\":\"%s\",\"name\":\"%s\",\"description\":\"d\",\"importance\":\"%s\",\"minimumLevel\":null,\"sourceEvidence\":\"e\",\"matchStatus\":\"%s\",\"userEvidence\":%s,\"alternativeGroup\":%s}"
                .formatted(cat, name, importance, match, evidence == null ? "null" : "\"" + evidence + "\"", group == null ? "null" : "\"" + group + "\"");
    }

    /** {@code extra} (optional) is appended inside the root object, e.g. {@code ,"assessment":"..."}. */
    private static AiCompletionResult titled(AiCompletionResult r, String title) {
        return new AiCompletionResult(r.content().replace("\"jobTitle\":\"Backend Engineer\"", "\"jobTitle\":\"" + title + "\""), 100, 100, "test-model");
    }

    private static AiCompletionResult ai(String requirementsJson, String extra) {
        String json = "{\"job\":{\"company\":\"Globex Labs\",\"jobTitle\":\"Backend Engineer\",\"location\":\"Berlin\"},\"requirements\":["
                + requirementsJson + "]" + (extra.isEmpty() ? ",\"assessment\":\"A short, specific assessment.\",\"cvStrategy\":{\"recommendation\":\"Lead with your strongest backend work.\"},\"projects\":[],\"nextActions\":[]"
                : extra) + "}";
        return new AiCompletionResult(json, 100, 100, "test-model");
    }
}
