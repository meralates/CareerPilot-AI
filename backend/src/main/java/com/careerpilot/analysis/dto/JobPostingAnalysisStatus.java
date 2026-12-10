package com.careerpilot.analysis.dto;

/** Bulk Job Analysis (FR-06) seçim ekranı ve sonucundaki "analiz edilmemiş/outdated" listeleri
 * için ilan başına özet durum. */
public record JobPostingAnalysisStatus(
        Long jobPostingId,
        String company,
        String position,
        String seniority,
        boolean hasAnalysis,
        boolean outdated,
        boolean saved) {
}
