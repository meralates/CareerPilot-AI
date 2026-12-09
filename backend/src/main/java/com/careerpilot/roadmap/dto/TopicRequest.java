package com.careerpilot.roadmap.dto;

import com.careerpilot.roadmap.TaskPriority;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TopicRequest(
        @Min(1) Integer monthIndex, @NotBlank @Size(max = 200) String title, @Size(max = 2000) String description,
        TaskPriority priority) {
}
