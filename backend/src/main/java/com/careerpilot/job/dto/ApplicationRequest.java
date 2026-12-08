package com.careerpilot.job.dto;

import com.careerpilot.job.ApplicationSource;
import com.careerpilot.job.ApplicationStatus;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record ApplicationRequest(
        @NotNull Long jobPostingId,
        Long resumeId,
        Long referralContactId,
        @NotNull ApplicationSource source,
        LocalDate appliedDate,
        @NotNull ApplicationStatus status,
        String notes) {
}
