package com.careerpilot.profile.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SkillResourceRequest(@NotBlank @Size(max = 200) String title, @Size(max = 500) String url, String notes) {
}
