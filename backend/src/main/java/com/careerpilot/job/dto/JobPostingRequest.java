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
        LocalDate deadline) {
}
