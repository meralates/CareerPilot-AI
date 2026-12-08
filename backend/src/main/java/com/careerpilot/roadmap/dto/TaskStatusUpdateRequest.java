package com.careerpilot.roadmap.dto;

import com.careerpilot.roadmap.RoadmapTaskStatus;
import jakarta.validation.constraints.NotNull;

public record TaskStatusUpdateRequest(@NotNull RoadmapTaskStatus status) {
}
