package com.careerpilot.job.dto;

import com.careerpilot.job.ImportOrigin;
import com.careerpilot.job.JobPosting;
import com.careerpilot.job.TechnicalRequirementsCodec;
import com.careerpilot.job.WorkMode;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record JobPostingResponse(
        Long id,
        String company,
        String position,
        String seniority,
        String location,
        WorkMode workMode,
        String url,
        String fullText,
        BigDecimal salary,
        LocalDate deadline,
        Instant createdAt,
        com.careerpilot.profile.EmploymentType employmentType,
        String experienceRequirements,
        java.util.List<String> technicalRequirements,
        String source,
        ImportOrigin importOrigin) {

    public static JobPostingResponse from(JobPosting jobPosting) {
        return new JobPostingResponse(
                jobPosting.getId(),
                jobPosting.getCompany(),
                jobPosting.getPosition(),
                jobPosting.getSeniority(),
                jobPosting.getLocation(),
                jobPosting.getWorkMode(),
                jobPosting.getUrl(),
                jobPosting.getFullText(),
                jobPosting.getSalary(),
                jobPosting.getDeadline(),
                jobPosting.getCreatedAt(),
                jobPosting.getEmploymentType(),
                jobPosting.getExperienceRequirements(),
                TechnicalRequirementsCodec.read(jobPosting.getTechnicalRequirements()),
                jobPosting.getSource(),
                jobPosting.getImportOrigin());
    }
}
