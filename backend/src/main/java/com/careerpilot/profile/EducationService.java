package com.careerpilot.profile;

import com.careerpilot.common.BadRequestException;
import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.profile.dto.EducationRequest;
import com.careerpilot.profile.dto.EducationResponse;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EducationService {

    private final EducationRepository educationRepository;
    private final ProfileService profileService;

    public EducationService(EducationRepository educationRepository, ProfileService profileService) {
        this.educationRepository = educationRepository;
        this.profileService = profileService;
    }

    @Transactional
    public List<EducationResponse> list() {
        Long profileId = profileService.getOrCreateProfile().getId();
        return educationRepository.findByUserProfileIdOrderByStartDateDesc(profileId).stream()
                .map(EducationResponse::from)
                .toList();
    }

    @Transactional
    public EducationResponse create(EducationRequest request) {
        validateDateRange(request.startDate(), request.endDate());
        Education education = new Education();
        education.setUserProfile(profileService.getOrCreateProfile());
        apply(education, request);
        return EducationResponse.from(educationRepository.save(education));
    }

    @Transactional
    public EducationResponse update(Long id, EducationRequest request) {
        validateDateRange(request.startDate(), request.endDate());
        Education education = findOwned(id);
        apply(education, request);
        return EducationResponse.from(education);
    }

    @Transactional
    public void delete(Long id) {
        Education education = findOwned(id);
        educationRepository.delete(education);
    }

    private Education findOwned(Long id) {
        Long profileId = profileService.getOrCreateProfile().getId();
        return educationRepository
                .findById(id)
                .filter(education -> education.getUserProfile().getId().equals(profileId))
                .orElseThrow(() -> new ResourceNotFoundException("Education entry not found: " + id));
    }

    private void apply(Education education, EducationRequest request) {
        education.setInstitution(request.institution());
        education.setDegree(request.degree());
        education.setFieldOfStudy(request.fieldOfStudy());
        education.setStartDate(request.startDate());
        education.setEndDate(request.endDate());
        education.setDescription(request.description());
    }

    private void validateDateRange(LocalDate start, LocalDate end) {
        if (start != null && end != null && end.isBefore(start)) {
            throw new BadRequestException("endDate cannot be before startDate");
        }
    }
}
