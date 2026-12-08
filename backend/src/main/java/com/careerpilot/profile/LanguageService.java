package com.careerpilot.profile;

import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.profile.dto.LanguageRequest;
import com.careerpilot.profile.dto.LanguageResponse;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LanguageService {

    private final LanguageRepository languageRepository;
    private final ProfileService profileService;

    public LanguageService(LanguageRepository languageRepository, ProfileService profileService) {
        this.languageRepository = languageRepository;
        this.profileService = profileService;
    }

    @Transactional
    public List<LanguageResponse> list() {
        Long profileId = profileService.getOrCreateProfile().getId();
        return languageRepository.findByUserProfileIdOrderByNameAsc(profileId).stream()
                .map(LanguageResponse::from)
                .toList();
    }

    @Transactional
    public LanguageResponse create(LanguageRequest request) {
        Language language = new Language();
        language.setUserProfile(profileService.getOrCreateProfile());
        apply(language, request);
        return LanguageResponse.from(languageRepository.save(language));
    }

    @Transactional
    public LanguageResponse update(Long id, LanguageRequest request) {
        Language language = findOwned(id);
        apply(language, request);
        return LanguageResponse.from(language);
    }

    @Transactional
    public void delete(Long id) {
        languageRepository.delete(findOwned(id));
    }

    private Language findOwned(Long id) {
        Long profileId = profileService.getOrCreateProfile().getId();
        return languageRepository
                .findById(id)
                .filter(language -> language.getUserProfile().getId().equals(profileId))
                .orElseThrow(() -> new ResourceNotFoundException("Language not found: " + id));
    }

    private void apply(Language language, LanguageRequest request) {
        language.setName(request.name());
        language.setProficiency(request.proficiency());
    }
}
