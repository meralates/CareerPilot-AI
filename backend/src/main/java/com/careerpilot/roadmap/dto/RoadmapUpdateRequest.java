package com.careerpilot.roadmap.dto;

import com.careerpilot.roadmap.RoadmapLifecycle;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Kısmi güncelleme: null alanlar değişmez. */
public record RoadmapUpdateRequest(
        @Size(max = 200) String title,
        @Size(max = 150) String targetRole,
        @Min(1) @Max(100) Integer weeklyStudyHours,
        LocalDate startDate,
        @Size(max = 2000) String personalObjectives,
        RoadmapLifecycle lifecycle) {
}
