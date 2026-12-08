package com.careerpilot.roadmap.dto;

import com.careerpilot.analysis.AnalysisStatus;
import com.careerpilot.roadmap.Roadmap;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;

public record RoadmapResponse(
        Long id,
        String targetRole,
        int horizonMonths,
        AnalysisStatus status,
        String modelUsed,
        String promptVersion,
        boolean outdated,
        String errorMessage,
        Integer inputTokens,
        Integer outputTokens,
        Instant createdAt,
        List<Long> sourceJobPostingIds,
        List<MonthlyPlanResponse> months,
        int completedTaskCount,
        int totalTaskCount,
        BigDecimal progressPercentage,
        String disclaimer) {

    private static final String DISCLAIMER =
            "This is a self-directed study plan grounded in your verified profile data. Completing it "
                    + "does not count as professional work experience and does not guarantee being hired. "
                    + "Skill levels in your profile are only ever changed by you, never automatically.";

    public static RoadmapResponse from(Roadmap roadmap, List<Long> sourceJobPostingIds, List<MonthlyPlanResponse> months) {
        int completed = months.stream().mapToInt(MonthlyPlanResponse::completedTaskCount).sum();
        int total = months.stream().mapToInt(MonthlyPlanResponse::totalTaskCount).sum();
        BigDecimal progress = total == 0
                ? null
                : BigDecimal.valueOf(completed).multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
        return new RoadmapResponse(
                roadmap.getId(),
                roadmap.getTargetRole(),
                roadmap.getHorizonMonths(),
                roadmap.getStatus(),
                roadmap.getModelUsed(),
                roadmap.getPromptVersion(),
                roadmap.isOutdated(),
                roadmap.getErrorMessage(),
                roadmap.getInputTokens(),
                roadmap.getOutputTokens(),
                roadmap.getCreatedAt(),
                sourceJobPostingIds,
                months,
                completed,
                total,
                progress,
                DISCLAIMER);
    }
}
