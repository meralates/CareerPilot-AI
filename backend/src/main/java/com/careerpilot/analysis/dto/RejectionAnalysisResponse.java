package com.careerpilot.analysis.dto;

import com.careerpilot.job.RejectionReason;
import java.util.List;

/**
 * Rejection &amp; Career Analysis. {@code statedReasons} yalnızca kullanıcının girdiği, ŞİRKET TARAFINDAN belirtilen
 * gerekçelerdir. {@code possibleMismatches} ise ilan analizinden türetilmiş, gerçek ret gerekçesi OLMAYAN olası
 * uyumsuzluklardır — iki küme asla birleştirilmez. Yanıt alınmaması ret sayılmaz ({@code noResponseCount} ayrıdır).
 */
public record RejectionAnalysisResponse(
        int submittedCount,
        int rejectedCount,
        int noResponseCount,
        int reasonNotRecordedCount,
        List<ReasonCount> statedReasons,
        List<FeedbackEntry> companyFeedback,
        List<PossibleMismatch> possibleMismatches,
        int rejectedWithAnalysisCount,
        List<PossibleMismatch> recurringSkillGaps,
        String statedReasonsNote,
        String inferredNote) {

    public record ReasonCount(RejectionReason reason, int count) {
    }

    public record FeedbackEntry(Long applicationId, Long jobPostingId, String company, String position,
            RejectionReason reason, String feedback) {
    }

    public record PossibleMismatch(String name, String category, int count, int mandatoryCount) {
    }
}
