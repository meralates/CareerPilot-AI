package com.careerpilot.profile.dto;

import com.careerpilot.profile.Resume;
import com.careerpilot.profile.ResumeType;
import java.time.Instant;

public record ResumeResponse(
        Long id,
        ResumeType type,
        String sourceFileName,
        boolean hasFile,
        boolean textExtracted,
        String extractedText,
        int version,
        Instant createdAt,
        Instant updatedAt) {

    public static ResumeResponse from(Resume resume) {
        return new ResumeResponse(
                resume.getId(),
                resume.getType(),
                resume.getSourceFileName(),
                resume.getStorageKey() != null,
                resume.getExtractedText() != null && !resume.getExtractedText().isBlank(),
                resume.getExtractedText(),
                resume.getVersion(),
                resume.getCreatedAt(),
                resume.getUpdatedAt());
    }
}
