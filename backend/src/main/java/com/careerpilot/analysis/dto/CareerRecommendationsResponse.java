package com.careerpilot.analysis.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Dashboard kariyer önerileri (Sprint 7). Tüm sayılar kullanıcının kendi güncel, benzersiz analizlerinden
 * deterministik hesaplanır. {@code userLevel == null}: yetkinlik envanterde yok (sıfır DEĞİL).
 */
public record CareerRecommendationsResponse(
        Scope scope,
        List<SkillFrequency> frequentSkills,
        List<SkillFrequency> recurringGaps,
        List<UnmetRequirement> frequentlyUnmetMandatory,
        List<LearningPriority> learningPriorities,
        List<TargetRole> targetRoles,
        String disclaimer) {

    public record Scope(int totalPostings, int analyzedPostings, int currentAnalyses, int outdatedExcluded,
            int duplicatesIgnored, int minimumRequired, boolean sufficient, String note) {
    }

    public record SkillFrequency(String name, int jobCount, BigDecimal percent, int mandatoryCount, int gapCount,
            int mandatoryGapCount, int metCount, int partialCount, int missingCount, int unverifiedCount, Short userLevel,
            Long skillId, boolean learningGoal) {
    }

    public record UnmetRequirement(String name, String category, int jobCount, int analyzedJobs) {
    }

    public record LearningPriority(String name, Long skillId, Short userLevel, boolean learningGoal, int jobCount,
            int analyzedJobs, int mandatoryCount, String rationale) {
    }

    public record ExampleJob(Long jobPostingId, String company) {
    }

    public record TargetRole(String title, int jobCount, BigDecimal averageTechnicalScore, boolean matchesProfileTarget,
            List<ExampleJob> examples) {
    }
}
