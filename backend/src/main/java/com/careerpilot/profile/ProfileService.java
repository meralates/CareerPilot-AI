package com.careerpilot.profile;

import com.careerpilot.profile.dto.ProfileResponse;
import com.careerpilot.profile.dto.ProfileUpdateRequest;
import java.util.Optional;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tek kullanıcılı uygulama: her zaman tam olarak bir {@link UserProfile} satırı vardır.
 * İlk erişimde yoksa otomatik oluşturulur — ayrı bir "profil oluştur" adımına gerek yoktur.
 */
@Service
public class ProfileService {

    private final UserProfileRepository userProfileRepository;
    private final ProfileSummaryGenerator summaryGenerator;
    private final com.careerpilot.common.CurrentUser currentUser;

    public ProfileService(UserProfileRepository userProfileRepository, @Lazy ProfileSummaryGenerator summaryGenerator,
            com.careerpilot.common.CurrentUser currentUser) {
        this.currentUser = currentUser;
        this.userProfileRepository = userProfileRepository;
        this.summaryGenerator = summaryGenerator;
    }

    /** Oturumdaki kullanıcının profili (oluşturmaz — salt okunur transaction'lar için güvenli). */
    public Optional<UserProfile> findProfile() {
        return userProfileRepository.findByUserId(currentUser.id());
    }

    @Transactional
    public UserProfile getOrCreateProfile() {
        return findProfile()
                .orElseGet(() -> {
                    UserProfile profile = new UserProfile();
                    profile.setUserId(currentUser.id());
                    profile.setFullName(currentUser.fullName());
                    profile.setEmail(currentUser.email());
                    return userProfileRepository.save(profile);
                });
    }

    @Transactional
    public ProfileResponse getProfile() {
        UserProfile profile = getOrCreateProfile();
        return ProfileResponse.from(profile, summaryGenerator.generate(profile));
    }

    @Transactional
    public ProfileResponse updateProfile(ProfileUpdateRequest request) {
        UserProfile profile = getOrCreateProfile();
        profile.setFullName(request.fullName());
        profile.setTargetPosition(request.targetPosition());
        profile.setEmail(blankToNull(request.email()));
        profile.setPhone(blankToNull(request.phone()));
        profile.setLocation(blankToNull(request.location()));
        profile.setLinkedinUrl(blankToNull(request.linkedinUrl()));
        profile.setGithubUrl(blankToNull(request.githubUrl()));
        profile.setWebsiteUrl(blankToNull(request.websiteUrl()));
        profile.setProfessionalSummary(blankToNull(request.professionalSummary()));
        return ProfileResponse.from(profile, summaryGenerator.generate(profile));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
