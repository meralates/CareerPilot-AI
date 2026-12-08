package com.careerpilot.profile.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record CertificateRequest(
        @NotBlank @Size(max = 200) String name,
        @Size(max = 200) String issuingOrganization,
        LocalDate issueDate,
        LocalDate expiryDate,
        @Size(max = 500) String credentialUrl) {
}
