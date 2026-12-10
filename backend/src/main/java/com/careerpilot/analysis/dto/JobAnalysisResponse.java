package com.careerpilot.analysis.dto;

import com.careerpilot.analysis.AlternativeGroups;
import com.careerpilot.analysis.AnalysisStatus;
import com.careerpilot.analysis.JobAnalysis;
import com.careerpilot.analysis.Requirement;
import com.careerpilot.analysis.RequirementMatchStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record JobAnalysisResponse(
        Long id,
        Long jobPostingId,
        Long resumeId,
        AnalysisStatus status,
        String modelUsed,
        String promptVersion,
        BigDecimal technicalScore,
        BigDecimal coverageRate,
        RequirementMatchStatus experienceEligibility,
        RequirementMatchStatus educationEligibility,
        RequirementMatchStatus languageEligibility,
        boolean outdated,
        String errorMessage,
        Integer inputTokens,
        Integer outputTokens,
        Instant createdAt,
        List<RequirementResponse> requirements,
        String disclaimer) {

    private static final String DISCLAIMER =
            "The Technical Match Score reflects textual/skill overlap only. It is not a hiring "
                    + "probability and does not guarantee an interview or offer.";

    public static JobAnalysisResponse from(JobAnalysis analysis, List<Requirement> requirements) {
        java.util.Set<Requirement> covered = AlternativeGroups.covered(requirements);
        return new JobAnalysisResponse(
                analysis.getId(),
                analysis.getJobPosting().getId(),
                analysis.getResume().getId(),
                analysis.getStatus(),
                analysis.getModelUsed(),
                analysis.getPromptVersion(),
                analysis.getTechnicalScore(),
                analysis.getCoverageRatio(),
                analysis.getExperienceEligibility(),
                analysis.getEducationEligibility(),
                analysis.getLanguageEligibility(),
                analysis.isOutdated(),
                analysis.getErrorMessage(),
                analysis.getInputTokens(),
                analysis.getOutputTokens(),
                analysis.getCreatedAt(),
                requirements.stream().map(r -> RequirementResponse.from(r, covered.contains(r))).toList(),
                DISCLAIMER);
    }
}
