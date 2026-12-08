package com.careerpilot.profile.dto;

import com.careerpilot.profile.UserProfile;
import java.time.Instant;

public record ProfileResponse(Long id, String fullName, String targetPosition, Instant updatedAt) {

    public static ProfileResponse from(UserProfile profile) {
        return new ProfileResponse(
                profile.getId(), profile.getFullName(), profile.getTargetPosition(), profile.getUpdatedAt());
    }
}
