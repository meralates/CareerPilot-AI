package com.careerpilot.profile.dto;

import com.careerpilot.profile.EmploymentType;
import com.careerpilot.profile.WorkExperience;
import java.time.LocalDate;

public record WorkExperienceResponse(
        Long id,
        String company,
        String title,
        EmploymentType employmentType,
        LocalDate startDate,
        LocalDate endDate,
        boolean current,
        String description) {

    public static WorkExperienceResponse from(WorkExperience experience) {
        return new WorkExperienceResponse(
                experience.getId(),
                experience.getCompany(),
                experience.getTitle(),
                experience.getEmploymentType(),
                experience.getStartDate(),
                experience.getEndDate(),
                experience.isCurrent(),
                experience.getDescription());
    }
}
