package com.careerpilot.insights;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.ApiFixtures;
import com.careerpilot.IntegrationTest;
import com.careerpilot.analysis.AnalysisStatus;
import com.careerpilot.analysis.JobAnalysis;
import com.careerpilot.analysis.JobAnalysisRepository;
import com.careerpilot.job.JobPosting;
import com.careerpilot.job.JobPostingRepository;
import com.careerpilot.profile.Resume;
import com.careerpilot.profile.ResumeRepository;
import com.careerpilot.profile.ResumeType;
import com.careerpilot.profile.UserProfile;
import com.careerpilot.profile.UserProfileRepository;
import com.careerpilot.roadmap.Roadmap;
import com.careerpilot.roadmap.RoadmapRepository;
import com.careerpilot.roadmap.RoadmapTask;
import com.careerpilot.roadmap.RoadmapTaskRepository;
import com.careerpilot.roadmap.RoadmapTaskStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
@WithMockUser(roles = "USER")
class DashboardAndInsightsModuleTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private Clock clock;
    @Autowired private com.careerpilot.common.CurrentUser currentUser;
    @Autowired private UserProfileRepository userProfileRepository;
    @Autowired private ResumeRepository resumeRepository;
    @Autowired private JobPostingRepository jobPostingRepository;
    @Autowired private JobAnalysisRepository jobAnalysisRepository;
    @Autowired private RoadmapRepository roadmapRepository;
    @Autowired private RoadmapTaskRepository roadmapTaskRepository;

    private ApiFixtures fx;
    private LocalDate today;

    @BeforeEach
    void setUp() {
        fx = new ApiFixtures(mockMvc, objectMapper);
        today = LocalDate.now(clock);
    }

    private String istanbulInstant(LocalDate date, int hour) {
        return date.atTime(hour, 0).atZone(clock.getZone()).toInstant().toString();
    }

    // ------------------------------------------------------------ dashboard

    @Test
    void dashboardWithNoDataIsEmptyWithoutFakeValues() throws Exception {
        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overview.totalApplications").value(0))
                .andExpect(jsonPath("$.overview.activeApplications").value(0))
                .andExpect(jsonPath("$.overview.upcomingInterviews").value(0))
                .andExpect(jsonPath("$.overview.pendingFollowUps").value(0))
                .andExpect(jsonPath("$.overview.learningProgress.percent").doesNotExist())
                .andExpect(jsonPath("$.overview.learningProgress.tasksTotal").value(0))
                .andExpect(jsonPath("$.recentApplications", empty()))
                .andExpect(jsonPath("$.upcomingDeadlines", empty()))
                .andExpect(jsonPath("$.upcomingInterviews", empty()))
                .andExpect(jsonPath("$.followUps", empty()))
                .andExpect(jsonPath("$.learningGoals", empty()))
                .andExpect(jsonPath("$.recentAnalyses", empty()))
                .andExpect(jsonPath("$.roadmap").doesNotExist());
    }

    @Test
    void dashboardMetricsAreComputedFromRealRecordsAndSortedByDate() throws Exception {
        // Başvurular: 1 saved (sayılmaz), APPLIED, INTERVIEW (2 planlı mülakat), REJECTED (planlı mülakatı sayılmaz)
        long savedJob = fx.job("SavedCo", "Dev", today.plusDays(2).toString(), null);
        fx.application(savedJob, "SAVED", "OTHER", null);
        long appliedJob = fx.job("AppliedCo", "Dev", today.plusDays(1).toString(), null);
        fx.application(appliedJob, "APPLIED", "LINKEDIN", today.toString());
        long interviewJob = fx.job("InterviewCo", "Dev", null, null);
        long interviewApp = fx.application(interviewJob, "APPLIED", "NETWORK", today.toString());
        fx.changeStatus(interviewApp, "INTERVIEW", "COMPANY_RESPONSE", istanbulInstant(today.plusDays(5), 10));
        fx.changeStatus(interviewApp, "INTERVIEW", "COMPANY_RESPONSE", istanbulInstant(today.plusDays(2), 15));
        long rejectedJob = fx.job("RejectedCo", "Dev", null, null);
        long rejectedApp = fx.application(rejectedJob, "APPLIED", "OTHER", today.toString());
        fx.changeStatus(rejectedApp, "INTERVIEW", null, istanbulInstant(today.plusDays(1), 9));
        fx.changeStatus(rejectedApp, "REJECTED", "COMPANY_RESPONSE", null);

        // Takipler: gecikmiş + yaklaşan + tamamlanmış (sayılmaz)
        long overdueContact = fx.contact("Overdue Person", "X");
        fx.interaction(overdueContact, today.minusDays(10).toString(), today.minusDays(3).toString());
        long soonContact = fx.contact("Soon Person", "Y");
        fx.interaction(soonContact, today.toString(), today.plusDays(4).toString());
        long doneContact = fx.contact("Done Person", "Z");
        fx.interaction(doneContact, today.minusDays(9).toString(), today.minusDays(5).toString());
        fx.interaction(doneContact, today.minusDays(4).toString(), null);

        fx.skill("Kubernetes", "IN_PROGRESS", today.plusDays(30).toString());
        fx.skill("Rust", "NOT_STARTED", null);

        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overview.totalApplications").value(3))
                .andExpect(jsonPath("$.overview.activeApplications").value(2))
                .andExpect(jsonPath("$.overview.upcomingInterviews").value(2))
                .andExpect(jsonPath("$.overview.pendingFollowUps").value(2))
                .andExpect(jsonPath("$.overview.learningProgress.inProgressGoals").value(1))
                .andExpect(jsonPath("$.recentApplications", hasSize(3)))
                // Yalnızca henüz başvurulmamış, son tarihi gelecekte olan ilan (SavedCo) — AppliedCo hariç.
                .andExpect(jsonPath("$.upcomingDeadlines", hasSize(1)))
                .andExpect(jsonPath("$.upcomingDeadlines[0].company").value("SavedCo"))
                .andExpect(jsonPath("$.upcomingDeadlines[0].daysLeft").value(2))
                // Mülakatlar tarihe göre artan
                .andExpect(jsonPath("$.upcomingInterviews[0].date").value(today.plusDays(2).toString()))
                .andExpect(jsonPath("$.upcomingInterviews[0].time").value("15:00:00"))
                .andExpect(jsonPath("$.upcomingInterviews[1].date").value(today.plusDays(5).toString()))
                // Takipler tarihe göre artan; gecikmiş olan işaretli ve önde
                .andExpect(jsonPath("$.followUps[0].contactName").value("Overdue Person"))
                .andExpect(jsonPath("$.followUps[0].overdue").value(true))
                .andExpect(jsonPath("$.followUps[1].contactName").value("Soon Person"))
                .andExpect(jsonPath("$.followUps[1].overdue").value(false))
                .andExpect(jsonPath("$.learningGoals", hasSize(1)))
                .andExpect(jsonPath("$.learningGoals[0].name").value("Kubernetes"));
    }

    @Test
    void roadmapProgressAndRecentAnalysesAreShownFromRealRecords() throws Exception {
        UserProfile profile = new UserProfile();
        profile.setUserId(currentUser.id());
        profile.setFullName("Fictional Tester");
        profile.setTargetPosition("Staff Engineer");
        profile = userProfileRepository.save(profile);

        Roadmap roadmap = new Roadmap();
        roadmap.setUserProfile(profile);
        roadmap.setTitle("Staff roadmap");
        roadmap.setTargetRole("Staff Engineer");
        roadmap.setHorizonMonths(6);
        roadmap.setGeneratedAt(Instant.now());
        roadmap.setModelUsed("test-model");
        roadmap.setPromptVersion("v1");
        roadmap.setCacheKey("dashboard-test-roadmap");
        roadmap.setStatus(AnalysisStatus.SUCCESS);
        roadmap = roadmapRepository.save(roadmap);
        RoadmapTaskStatus[] statuses = {RoadmapTaskStatus.DONE, RoadmapTaskStatus.PENDING, RoadmapTaskStatus.PENDING};
        for (int i = 0; i < statuses.length; i++) {
            RoadmapTask task = new RoadmapTask();
            task.setRoadmap(roadmap);
            task.setMonthIndex(i + 1);
            task.setTopic("Task " + i);
            task.setStatus(statuses[i]);
            roadmapTaskRepository.save(task);
        }

        JobPosting posting = new JobPosting();
        posting.setOwnerId(currentUser.id());
        posting.setCompany("AnalyzedCo");
        posting.setPosition("Platform Engineer");
        posting.setFullText("Fictional text");
        posting = jobPostingRepository.save(posting);
        Resume resume = new Resume();
        resume.setUserProfile(profile);
        resume.setType(ResumeType.MASTER);
        resume.setVersion(1);
        resume = resumeRepository.save(resume);
        JobAnalysis analysis = new JobAnalysis();
        analysis.setJobPosting(posting);
        analysis.setResume(resume);
        analysis.setProfileVersionHash("hash");
        analysis.setModelUsed("test-model");
        analysis.setPromptVersion("v1");
        analysis.setCacheKey("dashboard-test-analysis");
        analysis.setStatus(AnalysisStatus.SUCCESS);
        analysis.setTechnicalScore(new BigDecimal("72.50"));
        jobAnalysisRepository.save(analysis);

        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.careerGoal").value("Staff Engineer"))
                .andExpect(jsonPath("$.roadmap.tasksDone").value(1))
                .andExpect(jsonPath("$.roadmap.tasksTotal").value(3))
                .andExpect(jsonPath("$.roadmap.percent").value(33))
                .andExpect(jsonPath("$.overview.learningProgress.percent").value(33))
                .andExpect(jsonPath("$.recentAnalyses", hasSize(1)))
                .andExpect(jsonPath("$.recentAnalyses[0].company").value("AnalyzedCo"))
                .andExpect(jsonPath("$.recentAnalyses[0].technicalScore").value(72.5));
    }

    // ------------------------------------------------------------- insights

    @Test
    void insightsEndpointExcludesSavedAndHonoursFiltersAndResponseSource() throws Exception {
        for (int i = 0; i < 3; i++) { // SAVED ilanlar hiçbir sayıma girmez
            fx.application(fx.job("Saved" + i, "Dev", null, null), "SAVED", "LINKEDIN", null);
        }
        long a1 = fx.application(fx.job("A", "Backend Engineer", null, "Senior"), "APPLIED", "LINKEDIN", "2027-01-05");
        long a2 = fx.application(fx.job("B", "Backend Engineer", null, "Senior"), "APPLIED", "LINKEDIN", "2027-01-06");
        long a3 = fx.application(fx.job("C", "Data Engineer", null, null), "APPLIED", "NETWORK", "2027-01-07");
        fx.changeStatus(a1, "INTERVIEW", "COMPANY_RESPONSE", null);
        fx.changeStatus(a2, "REJECTED", null, null); // kullanıcının kendi güncellemesi
        fx.changeStatus(a3, "APPLIED", "AUTO_ACKNOWLEDGEMENT", null);

        mockMvc.perform(get("/api/insights"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metrics.totalApplications").value(3))
                .andExpect(jsonPath("$.metrics.responseRate.numerator").value(1))
                .andExpect(jsonPath("$.metrics.responseRate.denominator").value(3))
                .andExpect(jsonPath("$.metrics.responseRate.percentage").value(33.3))
                .andExpect(jsonPath("$.metrics.interviewRate.numerator").value(1))
                .andExpect(jsonPath("$.metrics.rejectionCount").value(1))
                .andExpect(jsonPath("$.funnel[0].count").value(3))
                .andExpect(jsonPath("$.seniority", hasSize(1)));

        mockMvc.perform(get("/api/insights").param("source", "LINKEDIN").param("targetRole", "backend engineer"))
                .andExpect(jsonPath("$.metrics.totalApplications").value(2))
                .andExpect(jsonPath("$.metrics.responseRate.percentage").value(50.0))
                .andExpect(jsonPath("$.metrics.responseRate.smallSample").value(true))
                .andExpect(jsonPath("$.metrics.responseRate.sufficientData").value(false))
                .andExpect(jsonPath("$.filterOptions.targetRoles", hasSize(2)));

        mockMvc.perform(get("/api/insights").param("from", "2027-01-06").param("to", "2027-01-06"))
                .andExpect(jsonPath("$.metrics.totalApplications").value(1));
        mockMvc.perform(get("/api/insights").param("from", "2027-02-01").param("to", "2027-01-01"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void insightsWithNoApplicationsReturnsZerosNotErrors() throws Exception {
        mockMvc.perform(get("/api/insights"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metrics.totalApplications").value(0))
                .andExpect(jsonPath("$.metrics.responseRate.percentage").doesNotExist())
                .andExpect(jsonPath("$.applicationsOverTime", empty()));
    }

    @Test
    @WithAnonymousUser
    void unauthenticatedAccessIsRejected() throws Exception {
        mockMvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/insights")).andExpect(status().isUnauthorized());
    }
}
