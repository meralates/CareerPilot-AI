package com.careerpilot.roadmap.dto;

import com.careerpilot.roadmap.RoadmapSkillTarget;

/** {@code currentLevel} envanterde yoksa null'dır (bilinmeyen seviye sıfır sayılmaz). */
public record SkillTargetResponse(Long id, Long skillId, String skillName, Short currentLevel, Short desiredLevel) {

    public static SkillTargetResponse from(RoadmapSkillTarget target) {
        return new SkillTargetResponse(
                target.getId(),
                target.getSkill() != null ? target.getSkill().getId() : null,
                target.getSkillName(),
                target.getSkill() != null ? target.getSkill().getCurrentLevel() : null,
                target.getDesiredLevel());
    }
}
