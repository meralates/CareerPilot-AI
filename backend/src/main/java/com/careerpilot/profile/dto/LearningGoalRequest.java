package com.careerpilot.profile.dto;

import com.careerpilot.profile.LearningStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** Bir yetkinlik için öğrenme hedefi oluşturma/güncelleme (Sprint 5). Hedef, yetkinlik seviyesini değiştirmez. */
public record LearningGoalRequest(
        @NotNull @Min(0) @Max(5) Short targetLevel,
        LearningStatus learningStatus,
        @Size(max = 2000) String learningObjective,
        LocalDate targetDate,
        @Valid List<SkillResourceRequest> resources) {
}
