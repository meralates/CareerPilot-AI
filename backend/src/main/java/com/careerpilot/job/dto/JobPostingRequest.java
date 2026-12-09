package com.careerpilot.job.dto;

import com.careerpilot.job.WorkMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record JobPostingRequest(
        @NotBlank @Size(max = 150) String company,
        @NotBlank @Size(max = 150) String position,
        @Size(max = 50) String seniority,
        @Size(max = 150) String location,
        WorkMode workMode,
        @Size(max = 500) String url,
        @NotBlank String fullText,
        BigDecimal salary,
        LocalDate deadline,
        com.careerpilot.profile.EmploymentType employmentType,
        String experienceRequirements,
        @jakarta.validation.constraints.Size(max = 60) java.util.List<@Size(max = 100) String> technicalRequirements,
        @Size(max = 100) String source) {

    /** Sprint 5 uyumlu kısa kurucu: yeni alanlar boş. */
    public JobPostingRequest(String company, String position, String seniority, String location, WorkMode workMode,
            String url, String fullText, BigDecimal salary, LocalDate deadline) {
        this(company, position, seniority, location, workMode, url, fullText, salary, deadline, null, null, null, null);
    }
}
