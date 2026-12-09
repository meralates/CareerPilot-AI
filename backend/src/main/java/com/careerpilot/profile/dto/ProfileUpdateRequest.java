package com.careerpilot.profile.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProfileUpdateRequest(
        @NotBlank @Size(max = 150) String fullName,
        @Size(max = 150) String targetPosition,
        @Email @Size(max = 254) String email,
        @Size(max = 40) String phone,
        @Size(max = 150) String location,
        @Size(max = 300) @Pattern(regexp = "^$|^https?://\\S+$", message = "must be an http(s) URL") String linkedinUrl,
        @Size(max = 300) @Pattern(regexp = "^$|^https?://\\S+$", message = "must be an http(s) URL") String githubUrl,
        @Size(max = 300) @Pattern(regexp = "^$|^https?://\\S+$", message = "must be an http(s) URL") String websiteUrl,
        @Size(max = 4000) String professionalSummary) {

    /** Eski istemciler için: yalnızca ad/pozisyon. */
    public ProfileUpdateRequest(String fullName, String targetPosition) {
        this(fullName, targetPosition, null, null, null, null, null, null, null);
    }
}
