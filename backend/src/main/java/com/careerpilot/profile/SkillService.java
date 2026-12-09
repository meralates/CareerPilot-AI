package com.careerpilot.profile;

import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.profile.dto.EntitySummary;
import com.careerpilot.profile.dto.SkillRequest;
import com.careerpilot.profile.dto.SkillResourceRequest;
import com.careerpilot.profile.dto.SkillResourceResponse;
import com.careerpilot.profile.dto.SkillResponse;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Yetkinlik seviyesi her zaman kullanıcı tarafından girilir; sistem hiçbir işlemden
 * (ör. tamamlanan bir öğrenme görevinden) otomatik olarak seviye/uzmanlık atamaz.
 */
@Service
public class SkillService {

    private final SkillRepository skillRepository;
    private final SkillResourceRepository skillResourceRepository;
    private final ProjectRepository projectRepository;
    private final ProfileService profileService;

    public SkillService(
            SkillRepository skillRepository,
            SkillResourceRepository skillResourceRepository,
            ProjectRepository projectRepository,
            ProfileService profileService) {
        this.skillRepository = skillRepository;
        this.skillResourceRepository = skillResourceRepository;
        this.projectRepository = projectRepository;
        this.profileService = profileService;
    }

    @Transactional
    public List<SkillResponse> search(String category, Short currentLevel, LearningStatus learningStatus) {
        Long profileId = profileService.getOrCreateProfile().getId();
        return skillRepository.search(profileId, category, currentLevel, learningStatus).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public SkillResponse create(SkillRequest request) {
        return toResponse(saveNew(profileService.getOrCreateProfile(), request));
    }

    Skill saveNew(UserProfile profile, SkillRequest request) {
        Skill skill = new Skill();
        skill.setUserProfile(profile);
        apply(skill, request);
        Skill saved = skillRepository.save(skill);
        replaceResources(saved, request.resources());
        return saved;
    }

    @Transactional
    public SkillResponse update(Long id, SkillRequest request) {
        Skill skill = findOwned(id);
        apply(skill, request);
        replaceResources(skill, request.resources());
        return toResponse(skill);
    }

    @Transactional
    public void delete(Long id) {
        Skill skill = findOwned(id);
        skillResourceRepository.deleteBySkillId(skill.getId());
        skillRepository.delete(skill);
    }

    private Skill findOwned(Long id) {
        Long profileId = profileService.getOrCreateProfile().getId();
        return skillRepository
                .findByIdAndUserProfileId(id, profileId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found: " + id));
    }

    private void apply(Skill skill, SkillRequest request) {
        skill.setName(request.name());
        skill.setCategory(request.category());
        skill.setCurrentLevel(request.currentLevel());
        skill.setTargetLevel(request.targetLevel());
        skill.setLearningStatus(request.learningStatus());
        skill.setNotes(request.notes());
        skill.setLearningGoal(request.learningGoal());
        skill.setTargetDate(request.targetDate());
    }

    private void replaceResources(Skill skill, List<SkillResourceRequest> resources) {
        skillResourceRepository.deleteBySkillId(skill.getId());
        if (resources == null) {
            return;
        }
        for (SkillResourceRequest resourceRequest : resources) {
            SkillResource resource = new SkillResource();
            resource.setSkill(skill);
            resource.setTitle(resourceRequest.title());
            resource.setUrl(resourceRequest.url());
            resource.setNotes(resourceRequest.notes());
            skillResourceRepository.save(resource);
        }
    }

    private SkillResponse toResponse(Skill skill) {
        List<SkillResourceResponse> resources = skillResourceRepository.findBySkillIdOrderByIdAsc(skill.getId())
                .stream()
                .map(SkillResourceResponse::from)
                .toList();
        List<EntitySummary> relatedProjects = projectRepository.findByRelatedSkills_IdOrderByNameAsc(skill.getId())
                .stream()
                .map(project -> new EntitySummary(project.getId(), project.getName()))
                .toList();
        return SkillResponse.from(skill, resources, relatedProjects);
    }
}
