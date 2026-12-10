package com.careerpilot.analysis.dto;

import java.math.BigDecimal;
import java.time.Instant;

/** Job Analysis geçmişi satırı (kullanıcı arayüzünden erişilebilir). */
public record AnalysisHistoryEntry(
        Long analysisId, Long jobPostingId, String company, String position, BigDecimal technicalScore,
        BigDecimal coverageRate, boolean outdated, String modelUsed, Instant createdAt, boolean saved, String opportunityKey) {
}
