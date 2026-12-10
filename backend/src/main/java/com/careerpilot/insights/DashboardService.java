package com.careerpilot.insights;

import com.careerpilot.analysis.AnalysisStatus;
import com.careerpilot.analysis.OpportunityIdentity;
import com.careerpilot.analysis.JobAnalysis;
import com.careerpilot.analysis.JobAnalysisRepository;
import com.careerpilot.insights.dto.DashboardResponse;
import com.careerpilot.insights.dto.DashboardResponse.FollowUpReminder;
import com.careerpilot.insights.dto.DashboardResponse.LearningGoal;
import com.careerpilot.insights.dto.DashboardResponse.LearningProgress;
import com.careerpilot.insights.dto.DashboardResponse.Overview;
import com.careerpilot.insights.dto.DashboardResponse.RecentAnalysis;
import com.careerpilot.insights.dto.DashboardResponse.RecentApplication;
import com.careerpilot.insights.dto.DashboardResponse.RoadmapProgress;
import com.careerpilot.insights.dto.DashboardResponse.UpcomingDeadline;
import com.careerpilot.insights.dto.DashboardResponse.UpcomingInterview;
import com.careerpilot.job.ApplicationRepository;
import com.careerpilot.job.ApplicationStatus;
import com.careerpilot.job.JobPosting;
import com.careerpilot.job.JobPostingRepository;
import com.careerpilot.job.StatusEvent;
import com.careerpilot.job.StatusEventRepository;
import com.careerpilot.network.FollowUpService;
import com.careerpilot.network.FollowUpService.FollowUp;
import com.careerpilot.profile.LearningStatus;
import com.careerpilot.profile.SkillRepository;
import com.careerpilot.profile.UserProfile;
import com.careerpilot.profile.UserProfileRepository;
import com.careerpilot.roadmap.ActiveRoadmapProvider;
import com.careerpilot.roadmap.RoadmapTask;
import com.careerpilot.roadmap.RoadmapTaskRepository;
import com.careerpilot.roadmap.RoadmapTaskStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Comparator;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Smart Dashboard: yeni veri üretmez veya saklamaz; mevcut modüllerin kayıtlarını tek bir salt okunur
 * işlemde özetler. Tüm sayılar gerçek kayıtlardan gelir (sahte/sabit değer ve rastgele yüzde yok).
 * Tarih/gün sınırları {@link Clock} ile (Europe/Istanbul) belirlenir.
 */
@Service
public class DashboardService {

    private static final int SECTION_LIMIT = 5;
    private static final int ANALYSIS_SCAN_LIMIT = 200;
    private static final Set<ApplicationStatus> ACTIVE_STATUSES =
            EnumSet.of(ApplicationStatus.APPLIED, ApplicationStatus.ASSESSMENT, ApplicationStatus.INTERVIEW);
    private static final Set<ApplicationStatus> CLOSED_STATUSES =
            EnumSet.of(ApplicationStatus.REJECTED, ApplicationStatus.WITHDRAWN);

    private final ApplicationRepository applicationRepository;
    private final JobPostingRepository jobPostingRepository;
    private final StatusEventRepository statusEventRepository;
    private final FollowUpService followUpService;
    private final SkillRepository skillRepository;
    private final UserProfileRepository userProfileRepository;
    private final ActiveRoadmapProvider activeRoadmapProvider;
    private final RoadmapTaskRepository roadmapTaskRepository;
    private final JobAnalysisRepository jobAnalysisRepository;
    private final Clock clock;
    private final com.careerpilot.common.CurrentUser currentUser;

    public DashboardService(
            ApplicationRepository applicationRepository,
            JobPostingRepository jobPostingRepository,
            StatusEventRepository statusEventRepository,
            FollowUpService followUpService,
            SkillRepository skillRepository,
            UserProfileRepository userProfileRepository,
            ActiveRoadmapProvider activeRoadmapProvider,
            RoadmapTaskRepository roadmapTaskRepository,
            JobAnalysisRepository jobAnalysisRepository,
            Clock clock,
            com.careerpilot.common.CurrentUser currentUser) {
        this.currentUser = currentUser;
        this.applicationRepository = applicationRepository;
        this.jobPostingRepository = jobPostingRepository;
        this.statusEventRepository = statusEventRepository;
        this.followUpService = followUpService;
        this.skillRepository = skillRepository;
        this.userProfileRepository = userProfileRepository;
        this.activeRoadmapProvider = activeRoadmapProvider;
        this.roadmapTaskRepository = roadmapTaskRepository;
        this.jobAnalysisRepository = jobAnalysisRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public DashboardResponse get() {
        ZoneId zone = clock.getZone();
        LocalDate today = LocalDate.now(clock);

        List<UpcomingInterview> interviews = upcomingInterviews(today, zone);
        List<FollowUp> pending = followUpService.pending();
        Long profileId = userProfileRepository.findByUserId(currentUser.id()).map(UserProfile::getId).orElse(-1L);
        List<LearningGoal> learningGoals = skillRepository
                .findByUserProfileIdAndLearningGoalActiveTrueAndLearningStatusOrderByTargetDateAscNameAsc(profileId, LearningStatus.IN_PROGRESS).stream()
                .map(s -> new LearningGoal(
                        s.getId(), s.getName(), s.getCurrentLevel(), s.getTargetLevel(), s.getLearningGoal(), s.getTargetDate()))
                .toList();
        RoadmapProgress roadmap = roadmapProgress();

        Overview overview = new Overview(
                (int) applicationRepository.countByJobPostingOwnerIdAndStatusNot(currentUser.id(), ApplicationStatus.SAVED),
                (int) applicationRepository.countByJobPostingOwnerIdAndStatusIn(currentUser.id(), ACTIVE_STATUSES),
                interviews.size(),
                pending.size(),
                new LearningProgress(
                        learningGoals.size(),
                        roadmap == null ? 0 : roadmap.tasksDone(),
                        roadmap == null ? 0 : roadmap.tasksTotal(),
                        roadmap == null ? null : roadmap.percent()));

        return new DashboardResponse(
                overview,
                applicationRepository.findRecentSubmitted(currentUser.id(), PageRequest.of(0, SECTION_LIMIT)).stream()
                        .map(a -> new RecentApplication(
                                a.getId(),
                                a.getJobPosting().getId(),
                                a.getJobPosting().getCompany(),
                                a.getJobPosting().getPosition(),
                                a.getStatus(),
                                a.getAppliedDate(),
                                a.getCreatedAt()))
                        .toList(),
                jobPostingRepository.findOpenDeadlinesFrom(currentUser.id(), today, PageRequest.of(0, SECTION_LIMIT)).stream()
                        .map(j -> toDeadline(j, today))
                        .toList(),
                interviews.stream().limit(SECTION_LIMIT).toList(),
                pending.stream()
                        .limit(SECTION_LIMIT)
                        .map(f -> new FollowUpReminder(
                                f.contactId(), f.contactName(), f.company(), f.followUpDate(), f.followUpDate().isBefore(today)))
                        .toList(),
                userProfileRepository.findByUserId(currentUser.id()).map(UserProfile::getTargetPosition).orElse(null),
                learningGoals.stream().limit(SECTION_LIMIT).toList(),
                roadmap,
                recentAnalyses());
    }

    /** Bugünün başlangıcından (Istanbul) itibaren planlanmış, kapanmamış (REJECTED/WITHDRAWN değil) mülakatlar. */
    private List<UpcomingInterview> upcomingInterviews(LocalDate today, ZoneId zone) {
        Instant from = today.atStartOfDay(zone).toInstant();
        Instant to = today.plusYears(1).atStartOfDay(zone).toInstant();
        return statusEventRepository.findInterviewsScheduledBetween(currentUser.id(), from, to).stream()
                .filter(e -> !CLOSED_STATUSES.contains(e.getApplication().getStatus()))
                .map(e -> toInterview(e, zone))
                .toList();
    }

    private static UpcomingInterview toInterview(StatusEvent event, ZoneId zone) {
        ZonedDateTime local = event.getScheduledAt().atZone(zone);
        JobPosting job = event.getApplication().getJobPosting();
        return new UpcomingInterview(
                event.getApplication().getId(),
                job.getId(),
                job.getCompany(),
                job.getPosition(),
                local.toLocalDate(),
                local.toLocalTime().withSecond(0).withNano(0));
    }

    private static UpcomingDeadline toDeadline(JobPosting job, LocalDate today) {
        return new UpcomingDeadline(
                job.getId(), job.getCompany(), job.getPosition(), job.getDeadline(),
                ChronoUnit.DAYS.between(today, job.getDeadline()));
    }

    private RoadmapProgress roadmapProgress() {
        return activeRoadmapProvider.find().map(roadmap -> {
            List<RoadmapTask> tasks = roadmapTaskRepository.findByRoadmapIdOrderByMonthIndexAscIdAsc(roadmap.getId());
            int done = (int) tasks.stream().filter(t -> t.getStatus() == RoadmapTaskStatus.DONE).count();
            Integer percent = tasks.isEmpty() ? null : (int) Math.round(done * 100.0 / tasks.size());
            return new RoadmapProgress(
                    roadmap.getId(), roadmap.getTargetRole(), roadmap.getHorizonMonths(), done, tasks.size(), percent,
                    roadmap.isOutdated());
        }).orElse(null);
    }

    /** Her fırsat bir kez: güncel olan, sonra en yeni analiz. Önceki sürümler silinmez (Job Analysis history). */
    private List<RecentAnalysis> recentAnalyses() {
        Map<String, List<JobAnalysis>> byOpportunity = new LinkedHashMap<>();
        jobAnalysisRepository.findRecentWithJob(currentUser.id(), AnalysisStatus.SUCCESS, PageRequest.of(0, ANALYSIS_SCAN_LIMIT))
                .forEach(a -> byOpportunity.computeIfAbsent(OpportunityIdentity.key(a.getJobPosting()), k -> new ArrayList<>()).add(a));
        // Sorgu en yeniden eskiye sıralıdır: güncel (outdated olmayan) ilk kayıt, yoksa en yeni kayıt temsil eder.
        return byOpportunity.values().stream()
                .map(versions -> toRecentAnalysis(
                        versions.stream().filter(a -> !a.isOutdated()).findFirst().orElse(versions.get(0)), versions.size() - 1))
                .sorted(Comparator.comparing(RecentAnalysis::createdAt).reversed())
                .limit(SECTION_LIMIT)
                .toList();
    }

    private static RecentAnalysis toRecentAnalysis(JobAnalysis analysis, int earlierVersions) {
        JobPosting job = analysis.getJobPosting();
        return new RecentAnalysis(
                analysis.getId(), job.getId(), job.getCompany(), job.getPosition(), analysis.getTechnicalScore(),
                analysis.getCreatedAt(), !job.isDraft(), analysis.isOutdated(),
                earlierVersions);
    }
}
