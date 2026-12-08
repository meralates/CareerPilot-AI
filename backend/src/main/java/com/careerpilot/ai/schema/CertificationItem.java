package com.careerpilot.ai.schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CertificationItem(String name, String issuingOrganization, String issueDate, String expiryDate) {
}
