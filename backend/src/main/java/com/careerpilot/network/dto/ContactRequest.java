package com.careerpilot.network.dto;

import com.careerpilot.network.ContactStatus;
import com.careerpilot.network.ReferralStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ContactRequest(
        @NotBlank @Size(max = 150) String fullName,
        @Size(max = 150) String company,
        @Size(max = 150) String title,
        @Size(max = 150) String university,
        Integer graduationYear,
        @Size(max = 500) String linkedinUrl,
        @Size(max = 200) String email,
        @Size(max = 50) String phone,
        @NotNull ContactStatus contactStatus,
        @NotNull ReferralStatus referralStatus,
        String notes,
        List<Long> categoryIds) {
}
