package com.careerpilot.profile.dto;

import com.careerpilot.profile.ResumeType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** PDF okunamadığında veya kullanıcı dosya yüklemeden metin girmek istediğinde kullanılır. */
public record ManualResumeRequest(@NotNull ResumeType type, @NotBlank String extractedText) {
}
