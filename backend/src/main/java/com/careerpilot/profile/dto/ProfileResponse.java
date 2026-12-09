package com.careerpilot.profile.dto;

import com.careerpilot.profile.UserProfile;
import java.time.Instant;

public record ProfileResponse(
        Long id,
        String fullName,
        String targetPosition,
        Instant updatedAt,
        String email,
        String phone,
        String location,
        String linkedinUrl,
        String githubUrl,
        String websiteUrl,
        /** Kullanıcının elle yazdığı özet; yoksa null. */
        String professionalSummary,
        /** Profil verisinden deterministik üretilen özet (AI yok); profilde veri yoksa null. */
        String generatedSummary,
        boolean hasPhoto) {

    public static ProfileResponse from(UserProfile profile, String generatedSummary) {
        return new ProfileResponse(
                profile.getId(), profile.getFullName(), profile.getTargetPosition(), profile.getUpdatedAt(),
                profile.getEmail(), profile.getPhone(), profile.getLocation(),
                profile.getLinkedinUrl(), profile.getGithubUrl(), profile.getWebsiteUrl(),
                profile.getProfessionalSummary(), generatedSummary, profile.getPhotoStorageKey() != null);
    }
}
