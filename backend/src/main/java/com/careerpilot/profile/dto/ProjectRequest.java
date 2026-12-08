package com.careerpilot.profile.dto;

import com.careerpilot.profile.ProjectStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ProjectRequest(
        @NotBlank @Size(max = 150) String name,
        String description,
        @NotNull ProjectStatus status,
        @Size(max = 500) String techStack,
        String architectureNotes,
        String responsibilities,
        String challenges,
        @Size(max = 500) String evidenceUrl,
        @Size(max = 500) String demoUrl,
        List<Long> relatedSkillIds) {
}
