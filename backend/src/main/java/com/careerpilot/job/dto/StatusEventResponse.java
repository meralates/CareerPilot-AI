package com.careerpilot.job.dto;

import com.careerpilot.job.ApplicationStatus;
import com.careerpilot.job.ResponseSource;
import com.careerpilot.job.StatusEvent;
import java.time.Instant;

public record StatusEventResponse(
        Long id,
        ApplicationStatus status,
        Instant eventAt,
        String notes,
        ResponseSource responseSource,
        Instant scheduledAt) {

    public static StatusEventResponse from(StatusEvent event) {
        return new StatusEventResponse(
                event.getId(),
                event.getStatus(),
                event.getEventAt(),
                event.getNotes(),
                event.getResponseSource(),
                event.getScheduledAt());
    }
}
