package com.careerpilot.profile.dto;

import com.careerpilot.profile.LearningStatus;
import com.careerpilot.profile.Skill;
import java.time.LocalDate;
import java.util.List;

public record SkillResponse(
        Long id,
        String name,
        String category,
        short currentLevel,
        short targetLevel,
        LearningStatus learningStatus,
        String notes,
        String learningGoal,
        LocalDate targetDate,
        List<SkillResourceResponse> resources,
        List<EntitySummary> relatedProjects,
        boolean learningGoalActive) {

    public static SkillResponse from(Skill skill, List<SkillResourceResponse> resources, List<EntitySummary> relatedProjects) {
        return new SkillResponse(
                skill.getId(),
                skill.getName(),
                skill.getCategory(),
                skill.getCurrentLevel(),
                skill.getTargetLevel(),
                skill.getLearningStatus(),
                skill.getNotes(),
                skill.getLearningGoal(),
                skill.getTargetDate(),
                resources,
                relatedProjects,
                skill.isLearningGoalActive());
    }
}
