package com.careerpilot.analysis.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * FR-06 toplu ilan analizi sonucu. Hiçbir alanı AI çağrısıyla üretilmez — tamamen daha önce
 * kaydedilmiş {@code JobAnalysis}/{@code Requirement} satırları üzerinden backend'de deterministik
 * olarak hesaplanır (bkz. {@code BulkJobAnalysisService}). Bu yüzden önbellek/model/prompt-versiyon
 * alanı yoktur — her çağrıda güncel veriyle yeniden hesaplanması ücretsizdir.
 */
public record BulkJobAnalysisResponse(
        int selectedCount,
        int analyzedCount,
        int notAnalyzedCount,
        int outdatedCount,
        BigDecimal coverageRate,
        List<JobPostingAnalysisStatus> notAnalyzedJobPostings,
        List<JobPostingAnalysisStatus> outdatedJobPostings,
        ImportanceDistribution importanceDistribution,
        MatchDistribution matchDistribution,
        List<TechnologyFrequency> technologyFrequency,
        List<TechnologyFrequency> topSkillGaps,
        String disclaimer) {

    private static final String DISCLAIMER =
            "This summary only reflects the job postings you selected and already have an AI analysis "
                    + "for. It is not a market-wide survey and does not guarantee that these are the only "
                    + "skills that matter.";

    public static BulkJobAnalysisResponse of(
            int selectedCount, int analyzedCount, int notAnalyzedCount, int outdatedCount,
            BigDecimal coverageRate,
            List<JobPostingAnalysisStatus> notAnalyzedJobPostings,
            List<JobPostingAnalysisStatus> outdatedJobPostings,
            ImportanceDistribution importanceDistribution,
            MatchDistribution matchDistribution,
            List<TechnologyFrequency> technologyFrequency,
            List<TechnologyFrequency> topSkillGaps) {
        return new BulkJobAnalysisResponse(
                selectedCount, analyzedCount, notAnalyzedCount, outdatedCount, coverageRate,
                notAnalyzedJobPostings, outdatedJobPostings, importanceDistribution, matchDistribution,
                technologyFrequency, topSkillGaps, DISCLAIMER);
    }
}
