package com.careerpilot.ai.schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record EducationItem(
        String institution,
        String degree,
        String fieldOfStudy,
        String startDate,
        String endDate,
        String description) {
}
