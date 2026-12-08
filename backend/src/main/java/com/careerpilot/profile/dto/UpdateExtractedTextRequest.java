package com.careerpilot.profile.dto;

import jakarta.validation.constraints.NotBlank;

public record UpdateExtractedTextRequest(@NotBlank String extractedText) {
}
