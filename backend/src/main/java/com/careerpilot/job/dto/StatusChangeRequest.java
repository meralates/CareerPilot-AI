package com.careerpilot.job.dto;

import com.careerpilot.job.ApplicationStatus;
import jakarta.validation.constraints.NotNull;

public record StatusChangeRequest(@NotNull ApplicationStatus status, String notes) {
}
