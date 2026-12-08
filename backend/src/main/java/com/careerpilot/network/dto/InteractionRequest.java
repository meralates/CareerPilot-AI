package com.careerpilot.network.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record InteractionRequest(@NotNull LocalDate interactionDate, LocalDate followUpDate, String notes) {
}
