package com.careerpilot.roadmap.dto;

import com.careerpilot.roadmap.RoadmapOrigin;
import com.careerpilot.roadmap.RoadmapTask;
import com.careerpilot.roadmap.RoadmapTaskStatus;
import com.careerpilot.roadmap.TaskPriority;
import java.time.Instant;
import java.time.LocalDate;

public record PracticalTaskResponse(
        Long id,
        int monthIndex,
        String description,
        RoadmapTaskStatus status,
        String relatedSkillName,
        String relatedProjectName,
        LocalDate dueDate,
        Long topicId,
        Integer weekIndex,
        TaskPriority priority,
        String notes,
        RoadmapOrigin origin,
        boolean userModified,
        Instant completedAt) {

    public static PracticalTaskResponse from(RoadmapTask task) {
        return new PracticalTaskResponse(
                task.getId(),
                task.getMonthIndex(),
                task.getTopic(),
                task.getStatus(),
                task.getLinkedSkill() != null ? task.getLinkedSkill().getName() : null,
                task.getLinkedProject() != null ? task.getLinkedProject().getName() : null,
                task.getDueDate(),
                task.getTopicGroup() != null ? task.getTopicGroup().getId() : null,
                task.getWeekIndex(),
                task.getPriority(),
                task.getNotes(),
                task.getOrigin(),
                task.isUserModified(),
                task.getCompletedAt());
    }
}
