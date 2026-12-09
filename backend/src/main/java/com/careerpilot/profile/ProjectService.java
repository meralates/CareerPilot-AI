package com.careerpilot.profile;

import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.profile.dto.ProjectRequest;
import com.careerpilot.profile.dto.ProjectResponse;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final SkillRepository skillRepository;
    private final ProfileService profileService;

    public ProjectService(ProjectRepository projectRepository, SkillRepository skillRepository, ProfileService profileService) {
        this.projectRepository = projectRepository;
        this.skillRepository = skillRepository;
        this.profileService = profileService;
    }

    @Transactional
    public List<ProjectResponse> list() {
        Long profileId = profileService.getOrCreateProfile().getId();
        return projectRepository.findByUserProfileIdOrderByNameAsc(profileId).stream()
                .map(ProjectResponse::from)
                .toList();
    }

    @Transactional
    public ProjectResponse get(Long id) {
        return ProjectResponse.from(findOwned(id));
    }

    @Transactional
    public ProjectResponse create(ProjectRequest request) {
        Project project = new Project();
        project.setUserProfile(profileService.getOrCreateProfile());
        apply(project, request);
        return ProjectResponse.from(projectRepository.save(project));
    }

    @Transactional
    public ProjectResponse update(Long id, ProjectRequest request) {
        Project project = findOwned(id);
        apply(project, request);
        return ProjectResponse.from(project);
    }

    @Transactional
    public void delete(Long id) {
        projectRepository.delete(findOwned(id));
    }

    private Project findOwned(Long id) {
        Long profileId = profileService.getOrCreateProfile().getId();
        return projectRepository
                .findByIdAndUserProfileId(id, profileId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + id));
    }

    private void apply(Project project, ProjectRequest request) {
        project.setName(request.name());
        project.setDescription(request.description());
        project.setStatus(request.status());
        project.setTechStack(request.techStack());
        project.setArchitectureNotes(request.architectureNotes());
        project.setResponsibilities(request.responsibilities());
        project.setChallenges(request.challenges());
        project.setEvidenceUrl(request.evidenceUrl());
        project.setDemoUrl(request.demoUrl());

        Set<Skill> relatedSkills = new HashSet<>();
        if (request.relatedSkillIds() != null && !request.relatedSkillIds().isEmpty()) {
            relatedSkills.addAll(skillRepository.findAllById(request.relatedSkillIds()).stream()
                    .filter(skill -> skill.getUserProfile().getId().equals(profileService.getOrCreateProfile().getId()))
                    .toList());
        }
        project.setRelatedSkills(relatedSkills);
    }
}
