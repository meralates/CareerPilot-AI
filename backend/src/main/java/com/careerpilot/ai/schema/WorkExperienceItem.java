package com.careerpilot.ai.schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Hem "workExperience" hem "internships" bölümleri için ortak şekil; ayrım {@code employmentType}
 * ile yapılır (değerler: FULL_TIME, PART_TIME, INTERNSHIP, FREELANCE, CONTRACT). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record WorkExperienceItem(
        String company,
        String title,
        String employmentType,
        String startDate,
        String endDate,
        boolean current,
        String description) {
}
