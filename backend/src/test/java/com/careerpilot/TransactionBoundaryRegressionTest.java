package com.careerpilot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.ai.OpenRouterClient;
import com.careerpilot.ai.dto.AiCompletionResult;
import com.careerpilot.analysis.JobAnalysisRepository;
import com.careerpilot.job.JobPostingRepository;
import com.careerpilot.profile.UserProfileRepository;
import com.careerpilot.roadmap.RoadmapRepository;
import com.careerpilot.roadmap.RoadmapTaskRepository;
import com.careerpilot.roadmap.RoadmapTaskStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Sprint 3E, task 2: Sprint 3D'de bulunan ve 109 otomatik testin HİÇBİRİ tarafından yakalanamayan
 * üç hatanın ({@code docs/CHALLENGES.md} #25/#26/#27) regresyon testleri — bilerek
 * {@link NonTransactionalIntegrationTest} kullanır, {@link IntegrationTest} DEĞİL: her
 * {@code mockMvc} çağrısı, gerçek bir üretim isteğinde olduğu gibi kendi taze transaction'ını ve
 * Hibernate oturumunu açar. {@code @IntegrationTest}'in sınıf seviyesindeki
 * {@code @Transactional}'ı bu üç hatayı da gizlerdi (tek, paylaşılan fiziksel
 * transaction/oturum nedeniyle) — bu dosyanın var olma amacı tam olarak budur.
 */
@NonTransactionalIntegrationTest
@WithMockUser(roles = "USER")
class TransactionBoundaryRegressionTest {

    private static final String ONE_SKILL_MET = """
            { "requirements": [
              { "category": "SKILL", "name": "Java", "description": "Backend language",
                "importance": "MANDATORY", "minimumLevel": null, "sourceEvidence": "Java required",
                "matchStatus": "MET", "userEvidence": "5 years of Java" }
            ] }
            """;

    private static final String PLAN_A = """
            { "months": [ { "monthIndex": 1, "objective": "Objective A", "prioritySkills": [], "technicalSubtopics": [],
              "practicalTasks": [{ "description": "Task A", "relatedSkillName": null, "relatedProjectName": null }],
              "suggestedPortfolioProjects": [], "completionCriteria": [], "skillGapRationale": "..." } ] }
            """;

    private static final String PLAN_B = """
            { "months": [ { "monthIndex": 1, "objective": "Objective B", "prioritySkills": [], "technicalSubtopics": [],
              "practicalTasks": [{ "description": "Task B", "relatedSkillName": null, "relatedProjectName": null }],
              "suggestedPortfolioProjects": [], "completionCriteria": [], "skillGapRationale": "..." } ] }
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private JobAnalysisRepository jobAnalysisRepository;

    @Autowired
    private RoadmapRepository roadmapRepository;

    @Autowired
    private RoadmapTaskRepository roadmapTaskRepository;

    @MockitoBean
    private OpenRouterClient openRouterClient;

    @BeforeEach
    void setUpProfileAndMasterCv() throws Exception {
        mockMvc.perform(put("/api/profile")
                .with(user("admin").roles("USER"))
                .contentType("application/json")
                .content("{\"fullName\":\"Jane Doe\",\"targetPosition\":\"Senior Backend Engineer\"}"));
        mockMvc.perform(post("/api/resumes/manual")
                .with(user("admin").roles("USER"))
                .contentType("application/json")
                .content("{\"type\":\"MASTER\",\"extractedText\":\"Jane Doe. 5 years of Java experience.\"}"));
    }

    /** Rollback YOKTUR (bkz. {@link NonTransactionalIntegrationTest}) — her test metodu kendi
     * commit edilen verisini burada elle temizler. {@code job_posting}/{@code user_profile}
     * silinmesi CASCADE ile (bkz. V1 migration) tüm bağımlı satırları (job_analysis, requirement,
     * preparation, resume, skill, project, roadmap, roadmap_task) da temizler. */
    @AfterEach
    void cleanUpCommittedData() {
        jobPostingRepository.deleteAll();
        userProfileRepository.deleteAll();
    }

    private Long createJobPosting(String fullText) throws Exception {
        String response = mockMvc.perform(post("/api/jobs")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("{\"company\":\"Acme\",\"position\":\"Backend Engineer\",\"fullText\":\"" + fullText + "\"}"))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }

    private long createSkill(String name) throws Exception {
        String response = mockMvc.perform(post("/api/skills")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("{\"name\":\"" + name + "\",\"currentLevel\":2,\"targetLevel\":4,"
                                + "\"learningStatus\":\"IN_PROGRESS\",\"resources\":[]}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }

    @Test
    void bulkAnalysisOfAnalyzedAndNeverAnalyzedPostingsTogetherSucceedsWithoutASharedTestTransaction() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(ONE_SKILL_MET, 100, 50, "test-model"));
        Long analyzed = createJobPosting("Java is required");
        mockMvc.perform(post("/api/jobs/" + analyzed + "/analysis").with(user("admin").roles("USER")))
                .andExpect(status().isOk());
        Long neverAnalyzed = createJobPosting("Python is required");

        // CHALLENGES.md #26: getLatest()'in attığı ResourceNotFoundException, hiç analiz
        // edilmemiş ilan için bu döngü içinde yakalansa bile paylaşılan transaction'ı rollback-only
        // işaretleyip commit'te UnexpectedRollbackException'a (500) yol açıyordu.
        // findLatestIfExists() (Optional) bu sınıf hatayı önler.
        mockMvc.perform(post("/api/bulk-job-analysis")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("{\"jobPostingIds\":[" + analyzed + "," + neverAnalyzed + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedCount").value(2))
                .andExpect(jsonPath("$.analyzedCount").value(1))
                .andExpect(jsonPath("$.notAnalyzedCount").value(1));
    }

    @Test
    void candidatesListRefreshesAnOutdatedFlagInPlaceWithoutAReadOnlyTransactionViolation() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(ONE_SKILL_MET, 100, 50, "test-model"));
        Long jobId = createJobPosting("Java is required");
        mockMvc.perform(post("/api/jobs/" + jobId + "/analysis").with(user("admin").roles("USER")))
                .andExpect(status().isOk());

        // Profili değiştir -> saklanmış analizin cache key'i artık eşleşmiyor -> outdated.
        createSkill("Kubernetes");

        // CHALLENGES.md #25: candidates() eskiden @Transactional(readOnly=true) idi; bu, aynı
        // çağrı içinde findLatestIfExists()'in yaptığı outdated-bayrağı UPDATE'ini bu testteki
        // gibi GERÇEK (test transaction'ı olmayan) bir PostgreSQL transaction'ında sessizce değil,
        // commit anında bir hata olarak yüzeye çıkarırdı.
        mockMvc.perform(get("/api/bulk-job-analysis/candidates").with(user("admin").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.jobPostingId==" + jobId + ")].outdated").value(true));

        mockMvc.perform(get("/api/jobs/" + jobId + "/analysis").with(user("admin").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outdated").value(true));
    }

    @Test
    void profileSnapshotHashIsStableAcrossSeparateHibernateSessions() throws Exception {
        // Alfabetik olmayan ekleme sırası (Zookeeper, Ant, Mango) — equals/hashCode override
        // etmeyen bir entity'nin HashSet'te varsayılan (identity tabanlı) yinelenme sırasının
        // oturumlar arası FARKLI çıkabileceği tam senaryo (CHALLENGES.md #27).
        long zookeeperId = createSkill("Zookeeper");
        long antId = createSkill("Ant");
        long mangoId = createSkill("Mango");
        mockMvc.perform(post("/api/projects")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("{\"name\":\"Order Service\",\"status\":\"IN_PROGRESS\",\"relatedSkillIds\":["
                                + zookeeperId + "," + antId + "," + mangoId + "]}"))
                .andExpect(status().isCreated());

        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(ONE_SKILL_MET, 100, 50, "test-model"));
        Long jobId = createJobPosting("Java is required");

        // Bu POST, kendi taze transaction'ında/Hibernate oturumunda ilk hash'i hesaplar.
        mockMvc.perform(post("/api/jobs/" + jobId + "/analysis").with(user("admin").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outdated").value(false));

        // Bu GET, TAMAMEN AYRI bir HTTP isteği/transaction/Hibernate oturumunda
        // refreshOutdatedFlag() -> profileSnapshotBuilder.build()'i YENİDEN tetikler — entity'ler
        // bu ikinci oturumda sıfırdan yüklenir (farklı nesne örnekleri/identity hash). Hash
        // deterministik olmasaydı bu, hiçbir şey değişmediği halde outdated=true'ya dönerdi.
        mockMvc.perform(get("/api/jobs/" + jobId + "/analysis").with(user("admin").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outdated").value(false));
    }

    @Test
    void cacheHitAvoidsAiCallAndForceReanalysisUpdatesTheSameRowInPlaceWithoutATestTransaction() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(ONE_SKILL_MET, 100, 50, "test-model"));
        Long jobId = createJobPosting("Java is required");

        mockMvc.perform(post("/api/jobs/" + jobId + "/analysis").with(user("admin").roles("USER"))).andExpect(status().isOk());
        mockMvc.perform(post("/api/jobs/" + jobId + "/analysis").with(user("admin").roles("USER"))).andExpect(status().isOk());
        verify(openRouterClient, times(1)).complete(any());

        mockMvc.perform(post("/api/jobs/" + jobId + "/analysis?force=true").with(user("admin").roles("USER")))
                .andExpect(status().isOk());
        verify(openRouterClient, times(2)).complete(any());

        assertThat(jobAnalysisRepository.findByJobPostingIdOrderByCreatedAtDesc(jobId)).hasSize(1);
    }

    @Test
    void previousRoadmapTaskProgressIsPreservedAfterANewGenerationWithDifferentContent() throws Exception {
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(PLAN_A, 400, 300, "test-model"));
        String firstResponse = mockMvc.perform(post("/api/roadmap").with(user("admin").roles("USER")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long firstTaskId = objectMapper.readTree(firstResponse).get("months").get(0).get("tasks").get(0).get("id").asLong();

        mockMvc.perform(patch("/api/roadmap/tasks/" + firstTaskId + "/status")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("{\"status\":\"DONE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedTaskCount").value(1));

        // Profil değişir -> cache key değişir -> force ile FARKLI içerikle yeniden üretim, mevcut
        // satırı yerinde güncellemek yerine YENİ bir Roadmap satırı oluşturur (bkz. RoadmapService).
        createSkill("Terraform");
        when(openRouterClient.complete(any())).thenReturn(new AiCompletionResult(PLAN_B, 400, 300, "test-model"));
        mockMvc.perform(post("/api/roadmap?force=true").with(user("admin").roles("USER"))).andExpect(status().isOk());

        assertThat(roadmapRepository.findAll()).hasSize(2);
        // Önceki plandaki görev ilerlemesi (DONE) kaybolmamıştır, yeni üretimden etkilenmemiştir.
        assertThat(roadmapTaskRepository.findById(firstTaskId).orElseThrow().getStatus())
                .isEqualTo(RoadmapTaskStatus.DONE);
    }
}
