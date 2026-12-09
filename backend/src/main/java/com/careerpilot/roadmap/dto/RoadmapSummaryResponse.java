package com.careerpilot.roadmap.dto;

import com.careerpilot.roadmap.Roadmap;
import com.careerpilot.roadmap.RoadmapLifecycle;
import com.careerpilot.roadmap.RoadmapOrigin;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Roadmap geçmişi listesi için hafif özet; ilerleme gerçek görev durumlarından hesaplanır. */
public record RoadmapSummaryResponse(
        Long id,
        String title,
        String targetRole,
        RoadmapOrigin origin,
        RoadmapLifecycle lifecycle,
        int horizonMonths,
        LocalDate startDate,
        Instant createdAt,
        int completedTaskCount,
        int totalTaskCount,
        BigDecimal progressPercentage) {

    public static RoadmapSummaryResponse from(Roadmap roadmap, int completed, int total) {
        return new RoadmapSummaryResponse(
                roadmap.getId(), roadmap.getTitle(), roadmap.getTargetRole(), roadmap.getOrigin(),
                roadmap.getLifecycle(), roadmap.getHorizonMonths(), roadmap.getStartDate(), roadmap.getCreatedAt(),
                completed, total, RoadmapResponse.progress(completed, total));
    }
}
