package com.careerpilot.insights.dto;

import com.careerpilot.job.ApplicationStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record DashboardResponse(
        Overview overview,
        List<RecentApplication> recentApplications,
        List<UpcomingDeadline> upcomingDeadlines,
        List<UpcomingInterview> upcomingInterviews,
        List<FollowUpReminder> followUps,
        String careerGoal,
        List<LearningGoal> learningGoals,
        RoadmapProgress roadmap,
        List<RecentAnalysis> recentAnalyses) {

    public record Overview(
            int totalApplications,
            int activeApplications,
            int upcomingInterviews,
            int pendingFollowUps,
            LearningProgress learningProgress) {}

    /** Aktif roadmap görevlerinden: done/total. Roadmap yoksa {@code percent} null. */
    public record LearningProgress(int inProgressGoals, int tasksDone, int tasksTotal, Integer percent) {}

    public record RecentApplication(
            Long applicationId,
            Long jobPostingId,
            String company,
            String position,
            ApplicationStatus status,
            LocalDate appliedDate,
            Instant createdAt) {}

    public record UpcomingDeadline(Long jobPostingId, String company, String position, LocalDate deadline, long daysLeft) {}

    public record UpcomingInterview(
            Long applicationId,
            Long jobPostingId,
            String company,
            String position,
            LocalDate date,
            LocalTime time) {}

    public record FollowUpReminder(
            Long contactId, String contactName, String company, LocalDate followUpDate, boolean overdue) {}

    public record LearningGoal(
            Long skillId, String name, int currentLevel, int targetLevel, String learningGoal, LocalDate targetDate) {}

    public record RoadmapProgress(
            Long roadmapId,
            String targetRole,
            int horizonMonths,
            int tasksDone,
            int tasksTotal,
            Integer percent,
            boolean outdated) {}

    public record RecentAnalysis(
            Long analysisId,
            Long jobPostingId,
            String company,
            String position,
            BigDecimal technicalScore,
            Instant createdAt,
            /** false: yalnızca analiz edildi (draft), henüz Job Management'a kaydedilmedi. */
            boolean saved,
            boolean outdated,
            /** Aynı fırsatın listede gösterilmeyen önceki analiz sayısı (Job Analysis history'de erişilir). */
            int earlierVersions) {}
}
