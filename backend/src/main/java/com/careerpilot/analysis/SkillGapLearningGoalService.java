package com.careerpilot.analysis;

import com.careerpilot.profile.LearningStatus;
import com.careerpilot.profile.ProfileService;
import com.careerpilot.profile.SkillRepository;
import com.careerpilot.profile.SkillService;
import com.careerpilot.profile.dto.LearningGoalRequest;
import com.careerpilot.profile.dto.SkillRequest;
import com.careerpilot.profile.dto.SkillResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Eksik bir yetkinliği doğrudan Learning Goal'a ekler (kullanıcı eylemi). Yetkinlik envanterde varsa yalnızca hedef
 * oluşturulur/güncellenir (seviye değişmez); yoksa "0 / henüz başlanmadı" olarak oluşturulur — seviye otomatik atanmaz.
 */
@Service
public class SkillGapLearningGoalService {

    private final SkillService skillService;
    private final SkillRepository skillRepository;
    private final ProfileService profileService;

    public SkillGapLearningGoalService(SkillService skillService, SkillRepository skillRepository, ProfileService profileService) {
        this.skillService = skillService;
        this.skillRepository = skillRepository;
        this.profileService = profileService;
    }

    @Transactional
    public SkillResponse addLearningGoal(String skillName, Short targetLevel) {
        Long profileId = profileService.getOrCreateProfile().getId();
        short target = targetLevel != null ? targetLevel : 3;
        return skillRepository.findByUserProfileIdOrderByNameAsc(profileId).stream()
                .filter(s -> s.getName().equalsIgnoreCase(skillName.trim())).findFirst()
                .map(existing -> skillService.saveLearningGoal(existing.getId(), new LearningGoalRequest(
                        (short) Math.max(target, existing.getCurrentLevel()), LearningStatus.NOT_STARTED,
                        "Close a skill gap seen in analyzed job postings", null, null)))
                .orElseGet(() -> skillService.create(new SkillRequest(skillName.trim(), null, (short) 0, target,
                        LearningStatus.NOT_STARTED, null, "Close a skill gap seen in analyzed job postings", null, null)));
    }
}
