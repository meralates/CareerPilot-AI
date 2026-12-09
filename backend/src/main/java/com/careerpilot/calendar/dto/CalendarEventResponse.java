package com.careerpilot.calendar.dto;

import com.careerpilot.calendar.CalendarEvent;
import com.careerpilot.calendar.CalendarEventType;
import java.time.LocalDate;
import java.time.LocalTime;

/** Manuel etkinliğin düzenleme için tam hâli. */
public record CalendarEventResponse(
        Long id,
        String title,
        CalendarEventType eventType,
        LocalDate date,
        LocalTime time,
        String description,
        Long jobPostingId,
        Long contactId) {

    public static CalendarEventResponse from(CalendarEvent event) {
        return new CalendarEventResponse(
                event.getId(),
                event.getTitle(),
                event.getEventType(),
                event.getEventDate(),
                event.getEventTime(),
                event.getNotes(),
                event.getJobPosting() != null ? event.getJobPosting().getId() : null,
                event.getContact() != null ? event.getContact().getId() : null);
    }
}
