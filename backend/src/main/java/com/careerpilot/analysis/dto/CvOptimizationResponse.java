package com.careerpilot.analysis.dto;

import com.careerpilot.analysis.AnalysisStatus;
import com.careerpilot.analysis.Preparation;
import java.time.Instant;
import java.util.List;

public record CvOptimizationResponse(
        Long id,
        Long jobPostingId,
        Long resumeId,
        AnalysisStatus status,
        String modelUsed,
        String promptVersion,
        boolean outdated,
        String errorMessage,
        Integer inputTokens,
        Integer outputTokens,
        Instant createdAt,
        List<RecommendationResponse> recommendations,
        String disclaimer) {

    private static final String DISCLAIMER =
            "These are advisory suggestions grounded in your verified profile data. Your CV is never "
                    + "changed automatically — review each suggestion and edit your own CV. This does not "
                    + "guarantee an ATS pass or an interview.";

    public static CvOptimizationResponse from(Preparation preparation, List<RecommendationResponse> recommendations) {
        return new CvOptimizationResponse(
                preparation.getId(),
                preparation.getJobPosting().getId(),
                preparation.getResume() != null ? preparation.getResume().getId() : null,
                preparation.getStatus(),
                preparation.getModelUsed(),
                preparation.getPromptVersion(),
                preparation.isOutdated(),
                preparation.getErrorMessage(),
                preparation.getInputTokens(),
                preparation.getOutputTokens(),
                preparation.getCreatedAt(),
                recommendations,
                DISCLAIMER);
    }
}
