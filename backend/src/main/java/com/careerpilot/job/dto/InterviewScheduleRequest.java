package com.careerpilot.job.dto;

import java.time.Instant;

/** Bir INTERVIEW durum kaydının planlanan zamanını belirler; {@code null} planı temizler. */
public record InterviewScheduleRequest(Instant scheduledAt) {
}
