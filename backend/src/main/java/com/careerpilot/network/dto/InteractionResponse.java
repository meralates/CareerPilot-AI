package com.careerpilot.network.dto;

import com.careerpilot.network.Interaction;
import java.time.LocalDate;

public record InteractionResponse(Long id, LocalDate interactionDate, LocalDate followUpDate, String notes) {

    public static InteractionResponse from(Interaction interaction) {
        return new InteractionResponse(
                interaction.getId(), interaction.getInteractionDate(), interaction.getFollowUpDate(), interaction.getNotes());
    }
}
