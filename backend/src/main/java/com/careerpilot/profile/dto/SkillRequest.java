package com.careerpilot.profile.dto;

import com.careerpilot.profile.LearningStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public record SkillRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 100) String category,
        @Min(0) @Max(5) short currentLevel,
        @Min(0) @Max(5) short targetLevel,
        @NotNull LearningStatus learningStatus,
        String notes,
        String learningGoal,
        LocalDate targetDate,
        @Valid List<SkillResourceRequest> resources) {
}
