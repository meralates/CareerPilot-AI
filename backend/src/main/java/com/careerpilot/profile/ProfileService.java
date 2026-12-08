package com.careerpilot.profile;

import com.careerpilot.profile.dto.ProfileResponse;
import com.careerpilot.profile.dto.ProfileUpdateRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tek kullanıcılı uygulama: her zaman tam olarak bir {@link UserProfile} satırı vardır.
 * İlk erişimde yoksa otomatik oluşturulur — ayrı bir "profil oluştur" adımına gerek yoktur.
 */
@Service
public class ProfileService {

    private final UserProfileRepository userProfileRepository;

    public ProfileService(UserProfileRepository userProfileRepository) {
        this.userProfileRepository = userProfileRepository;
    }

    @Transactional
    public UserProfile getOrCreateProfile() {
        return userProfileRepository.findAll().stream()
                .findFirst()
                .orElseGet(() -> {
                    UserProfile profile = new UserProfile();
                    profile.setFullName("");
                    return userProfileRepository.save(profile);
                });
    }

    @Transactional
    public ProfileResponse getProfile() {
        return ProfileResponse.from(getOrCreateProfile());
    }

    @Transactional
    public ProfileResponse updateProfile(ProfileUpdateRequest request) {
        UserProfile profile = getOrCreateProfile();
        profile.setFullName(request.fullName());
        profile.setTargetPosition(request.targetPosition());
        return ProfileResponse.from(profile);
    }
}
