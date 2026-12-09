package com.careerpilot.roadmap.dto;

import com.careerpilot.roadmap.RoadmapTaskStatus;
import com.careerpilot.roadmap.TaskPriority;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Kısmi güncelleme (null = değişmez). Başka ay/haftaya taşımak {@code monthIndex}/{@code weekIndex} ile
 * yapılır; {@code dueDate} verilmezse ve plan başlangıç tarihi varsa vade yeni konuma göre yeniden hesaplanır.
 * {@code clearTopic=true} görevi konu grubundan çıkarır.
 */
public record TaskUpdateRequest(
        @Size(min = 1, max = 300) String title,
        @Min(1) Integer monthIndex,
        @Min(1) @Max(5) Integer weekIndex,
        LocalDate dueDate,
        TaskPriority priority,
        @Size(max = 2000) String notes,
        Long topicId,
        Boolean clearTopic,
        RoadmapTaskStatus status) {
}
