package com.careerpilot.profile.dto;

import com.careerpilot.profile.EmploymentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record WorkExperienceRequest(
        @NotBlank @Size(max = 200) String company,
        @NotBlank @Size(max = 150) String title,
        @NotNull EmploymentType employmentType,
        LocalDate startDate,
        LocalDate endDate,
        boolean current,
        String description) {
}
