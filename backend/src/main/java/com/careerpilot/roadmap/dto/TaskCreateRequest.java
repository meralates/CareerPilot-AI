package com.careerpilot.roadmap.dto;

import com.careerpilot.roadmap.TaskPriority;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** {@code skillName} (metin) verilirse sahibin envanterinde aynı adlı yetkinlik varsa bağlanır; yoksa yok sayılır. */
public record TaskCreateRequest(
        @NotBlank @Size(max = 300) String title,
        @Min(1) int monthIndex,
        @Min(1) @Max(5) Integer weekIndex,
        LocalDate dueDate,
        TaskPriority priority,
        @Size(max = 2000) String notes,
        Long topicId,
        @Size(max = 100) String skillName) {
}
