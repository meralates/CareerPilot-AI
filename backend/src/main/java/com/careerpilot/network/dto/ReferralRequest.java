package com.careerpilot.network.dto;

import com.careerpilot.network.ReferralStatus;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record ReferralRequest(@NotNull ReferralStatus status, LocalDate referralDate, String notes) {
}
