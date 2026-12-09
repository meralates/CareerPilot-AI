package com.careerpilot.calendar.dto;

import com.careerpilot.calendar.CalendarEventType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalTime;

public record CalendarEventRequest(
        @NotBlank @Size(max = 200) String title,
        @NotNull CalendarEventType eventType,
        @NotNull LocalDate date,
        LocalTime time,
        String description,
        Long jobPostingId,
        Long contactId) {
}
