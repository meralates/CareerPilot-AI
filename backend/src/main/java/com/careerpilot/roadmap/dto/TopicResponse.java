package com.careerpilot.roadmap.dto;

import com.careerpilot.roadmap.RoadmapOrigin;
import com.careerpilot.roadmap.RoadmapTopic;
import com.careerpilot.roadmap.TaskPriority;

public record TopicResponse(
        Long id, int monthIndex, String title, String description, TaskPriority priority, RoadmapOrigin origin) {

    public static TopicResponse from(RoadmapTopic topic) {
        return new TopicResponse(
                topic.getId(), topic.getMonthIndex(), topic.getTitle(), topic.getDescription(),
                topic.getPriority(), topic.getOrigin());
    }
}
