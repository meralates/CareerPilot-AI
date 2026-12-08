package com.careerpilot.roadmap.dto;

import com.careerpilot.roadmap.RoadmapTask;
import com.careerpilot.roadmap.RoadmapTaskStatus;
import java.time.LocalDate;

public record PracticalTaskResponse(
        Long id,
        int monthIndex,
        String description,
        RoadmapTaskStatus status,
        String relatedSkillName,
        String relatedProjectName,
        LocalDate dueDate) {

    public static PracticalTaskResponse from(RoadmapTask task) {
        return new PracticalTaskResponse(
                task.getId(),
                task.getMonthIndex(),
                task.getTopic(),
                task.getStatus(),
                task.getLinkedSkill() != null ? task.getLinkedSkill().getName() : null,
                task.getLinkedProject() != null ? task.getLinkedProject().getName() : null,
                task.getDueDate());
    }
}
