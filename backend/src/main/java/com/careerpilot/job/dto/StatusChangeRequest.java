package com.careerpilot.job.dto;

import com.careerpilot.job.ApplicationStatus;
import com.careerpilot.job.ResponseSource;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

/**
 * {@code responseSource} verilmezse {@link ResponseSource#USER_UPDATE} sayılır (kullanıcının kendi
 * güncellemesi şirket geri dönüşü kabul edilmez). {@code scheduledAt} yalnızca INTERVIEW içindir.
 */
public record StatusChangeRequest(
        @NotNull ApplicationStatus status, String notes, ResponseSource responseSource, Instant scheduledAt) {
}
