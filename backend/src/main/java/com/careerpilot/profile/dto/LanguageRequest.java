package com.careerpilot.profile.dto;

import com.careerpilot.profile.LanguageProficiency;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LanguageRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull LanguageProficiency proficiency) {
}
