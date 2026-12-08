package com.careerpilot.analysis.dto;

import com.careerpilot.analysis.AnalysisStatus;
import com.careerpilot.analysis.Preparation;
import java.time.Instant;
import java.util.List;

public record InterviewPreparationResponse(
        Long id,
        Long jobPostingId,
        AnalysisStatus status,
        String modelUsed,
        String promptVersion,
        boolean outdated,
        String errorMessage,
        Integer inputTokens,
        Integer outputTokens,
        Instant createdAt,
        List<StudyTopicResponse> topics,
        String disclaimer) {

    private static final String DISCLAIMER =
            "This is a topic-based study guide grounded in your verified profile data, not a question "
                    + "bank, answer scoring, or a live interview simulation.";

    public static InterviewPreparationResponse from(Preparation preparation, List<StudyTopicResponse> topics) {
        return new InterviewPreparationResponse(
                preparation.getId(),
                preparation.getJobPosting().getId(),
                preparation.getStatus(),
                preparation.getModelUsed(),
                preparation.getPromptVersion(),
                preparation.isOutdated(),
                preparation.getErrorMessage(),
                preparation.getInputTokens(),
                preparation.getOutputTokens(),
                preparation.getCreatedAt(),
                topics,
                DISCLAIMER);
    }
}
