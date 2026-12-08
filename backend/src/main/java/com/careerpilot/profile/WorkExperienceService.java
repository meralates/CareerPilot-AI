package com.careerpilot.profile;

import com.careerpilot.common.BadRequestException;
import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.profile.dto.WorkExperienceRequest;
import com.careerpilot.profile.dto.WorkExperienceResponse;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkExperienceService {

    private final WorkExperienceRepository workExperienceRepository;
    private final ProfileService profileService;

    public WorkExperienceService(WorkExperienceRepository workExperienceRepository, ProfileService profileService) {
        this.workExperienceRepository = workExperienceRepository;
        this.profileService = profileService;
    }

    @Transactional
    public List<WorkExperienceResponse> list() {
        Long profileId = profileService.getOrCreateProfile().getId();
        return workExperienceRepository.findByUserProfileIdOrderByStartDateDesc(profileId).stream()
                .map(WorkExperienceResponse::from)
                .toList();
    }

    @Transactional
    public WorkExperienceResponse create(WorkExperienceRequest request) {
        validate(request);
        WorkExperience experience = new WorkExperience();
        experience.setUserProfile(profileService.getOrCreateProfile());
        apply(experience, request);
        return WorkExperienceResponse.from(workExperienceRepository.save(experience));
    }

    @Transactional
    public WorkExperienceResponse update(Long id, WorkExperienceRequest request) {
        validate(request);
        WorkExperience experience = findOwned(id);
        apply(experience, request);
        return WorkExperienceResponse.from(experience);
    }

    @Transactional
    public void delete(Long id) {
        workExperienceRepository.delete(findOwned(id));
    }

    private WorkExperience findOwned(Long id) {
        Long profileId = profileService.getOrCreateProfile().getId();
        return workExperienceRepository
                .findById(id)
                .filter(experience -> experience.getUserProfile().getId().equals(profileId))
                .orElseThrow(() -> new ResourceNotFoundException("Work experience entry not found: " + id));
    }

    private void apply(WorkExperience experience, WorkExperienceRequest request) {
        experience.setCompany(request.company());
        experience.setTitle(request.title());
        experience.setEmploymentType(request.employmentType());
        experience.setStartDate(request.startDate());
        experience.setEndDate(request.current() ? null : request.endDate());
        experience.setCurrent(request.current());
        experience.setDescription(request.description());
    }

    private void validate(WorkExperienceRequest request) {
        LocalDate start = request.startDate();
        LocalDate end = request.endDate();
        if (!request.current() && start != null && end != null && end.isBefore(start)) {
            throw new BadRequestException("endDate cannot be before startDate");
        }
    }
}
