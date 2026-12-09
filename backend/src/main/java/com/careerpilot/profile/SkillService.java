package com.careerpilot.profile;

import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.profile.dto.EntitySummary;
import com.careerpilot.profile.dto.LearningGoalRequest;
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

    /**
     * Yeni yetkinlik. Öğrenme alanları verilmemişse düz bir envanter kaydıdır (hedef seviye = mevcut
     * seviye, durum NOT_STARTED, öğrenme hedefi YOK). Alanlardan biri açıkça verilmişse (eski içe
     * aktarma formatı) kayıt öğrenme hedefi olarak da işaretlenir.
     */
    Skill saveNew(UserProfile profile, SkillRequest request) {
        Skill skill = new Skill();
        skill.setUserProfile(profile);
        skill.setName(request.name());
        skill.setCategory(request.category());
        skill.setCurrentLevel(request.currentLevel());
        skill.setNotes(request.notes());
        boolean hasLearningFields = request.targetLevel() != null || request.learningStatus() != null
                || request.learningGoal() != null || request.targetDate() != null
                || (request.resources() != null && !request.resources().isEmpty());
        skill.setLearningGoalActive(hasLearningFields);
        skill.setTargetLevel(request.targetLevel() != null ? request.targetLevel() : request.currentLevel());
        skill.setLearningStatus(request.learningStatus() != null ? request.learningStatus() : LearningStatus.NOT_STARTED);
        skill.setLearningGoal(request.learningGoal());
        skill.setTargetDate(request.targetDate());
        Skill saved = skillRepository.save(skill);
        if (hasLearningFields) {
            replaceResources(saved, request.resources());
        }
        return saved;
    }

    /** Yalnızca envanter alanlarını (ad, kategori, seviye, not) günceller; öğrenme hedefine dokunmaz. */
    @Transactional
    public SkillResponse update(Long id, SkillRequest request) {
        Skill skill = findOwned(id);
        skill.setName(request.name());
        skill.setCategory(request.category());
        skill.setCurrentLevel(request.currentLevel());
        skill.setNotes(request.notes());
        if (!skill.isLearningGoalActive()) {
            skill.setTargetLevel(request.currentLevel());
        }
        return toResponse(skill);
    }

    /** Var olan bir yetkinlik için öğrenme hedefi oluşturur veya günceller; currentLevel değişmez. */
    @Transactional
    public SkillResponse saveLearningGoal(Long id, LearningGoalRequest request) {
        Skill skill = findOwned(id);
        skill.setLearningGoalActive(true);
        skill.setTargetLevel(request.targetLevel());
        skill.setLearningStatus(request.learningStatus() != null ? request.learningStatus() : LearningStatus.NOT_STARTED);
        skill.setLearningGoal(request.learningObjective());
        skill.setTargetDate(request.targetDate());
        replaceResources(skill, request.resources());
        return toResponse(skill);
    }

    /** Öğrenme hedefini kaldırır; yetkinlik (ve seviyesi) envanterde kalır. */
    @Transactional
    public SkillResponse removeLearningGoal(Long id) {
        Skill skill = findOwned(id);
        skillResourceRepository.deleteBySkillId(skill.getId());
        skill.setLearningGoalActive(false);
        skill.setTargetLevel(skill.getCurrentLevel());
        skill.setLearningStatus(LearningStatus.NOT_STARTED);
        skill.setLearningGoal(null);
        skill.setTargetDate(null);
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
