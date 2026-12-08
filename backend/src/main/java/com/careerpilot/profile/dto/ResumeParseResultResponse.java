package com.careerpilot.profile.dto;

import com.careerpilot.ai.schema.CvExtractionResult;
import com.careerpilot.profile.ParseStatus;
import java.time.Instant;

public record ResumeParseResultResponse(
        Long id,
        Long resumeId,
        ParseStatus status,
        String modelUsed,
        String promptVersion,
        CvExtractionResult extractedData,
        String errorMessage,
        Integer inputTokens,
        Integer outputTokens,
        Instant createdAt) {
}
