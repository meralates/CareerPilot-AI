package com.careerpilot.profile.dto;

import com.careerpilot.profile.Certificate;
import java.time.LocalDate;

public record CertificateResponse(
        Long id,
        String name,
        String issuingOrganization,
        LocalDate issueDate,
        LocalDate expiryDate,
        String credentialUrl) {

    public static CertificateResponse from(Certificate certificate) {
        return new CertificateResponse(
                certificate.getId(),
                certificate.getName(),
                certificate.getIssuingOrganization(),
                certificate.getIssueDate(),
                certificate.getExpiryDate(),
                certificate.getCredentialUrl());
    }
}
