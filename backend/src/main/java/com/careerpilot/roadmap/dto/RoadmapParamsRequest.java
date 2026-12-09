package com.careerpilot.roadmap.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/**
 * Hem "Create Manually" hem "Generate with AI" için ortak parametreler. Süre 1-24 ay (1/2/3/6 hazır
 * seçimler, diğerleri özel süre). Seçilen yetkinlikler dışındaki envanter yetkinlikleri yalnızca profil
 * bağlamıdır; zorunlu öğrenme görevi olmaz.
 */
public record RoadmapParamsRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 150) String targetRole,
        @Min(1) @Max(24) int durationMonths,
        @Min(1) @Max(100) Integer weeklyStudyHours,
        LocalDate startDate,
        @Valid @Size(max = 30) List<SkillTargetRequest> skills,
        @Size(max = 2000) String personalObjectives,
        @Size(max = 20) List<Long> jobPostingIds) {

    public List<SkillTargetRequest> skillsOrEmpty() {
        return skills == null ? List.of() : skills;
    }

    public List<Long> jobPostingIdsOrEmpty() {
        return jobPostingIds == null ? List.of() : jobPostingIds;
    }
}
