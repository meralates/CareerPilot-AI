package com.careerpilot.network.dto;

import com.careerpilot.network.Referral;
import com.careerpilot.network.ReferralStatus;
import java.time.LocalDate;

public record ReferralResponse(Long id, ReferralStatus status, LocalDate referralDate, String notes) {

    public static ReferralResponse from(Referral referral) {
        return new ReferralResponse(referral.getId(), referral.getStatus(), referral.getReferralDate(), referral.getNotes());
    }
}
