package com.careerpilot.analysis.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Market &amp; Skill Gap Analysis (Sprint 6). Tüm sayılar kullanıcının KENDİ güncel AI analizlerinden (ilan kaydedilmiş olsun olmasın)
 * deterministik hesaplanır; piyasa genelini temsil ettiği iddia edilmez. Envanterde olmayan yetkinliğin seviyesi
 * {@code null}'dır (sıfır sayılmaz).
 */
public record SkillGapResponse(
        Coverage coverage,
        List<SkillDemand> skills,
        List<SkillDemand> priorities,
        TargetRoleCompatibility targetRole,
        List<GroupComparison> byPosition,
        List<GroupComparison> bySeniority,
        boolean insufficientData,
        String note,
        String disclaimer) {

    public record Coverage(int totalJobs, int analyzedJobs, int notAnalyzedJobs, int outdatedJobs, int unsavedAnalyzedJobs,
            BigDecimal coverageRate, String dataSource) {
    }

    /**
     * {@code classification}: MATCHED | PARTIAL | MISSING | UNVERIFIED — ilanların analiz anındaki eşleşme durumlarından
     * deterministik türetilir (bkz. MarketSkillGapService). {@code userLevel}: envanterdeki seviye veya bilinmiyorsa null.
     */
    public record SkillDemand(
            String name,
            int occurrenceCount,
            BigDecimal frequencyPercent,
            int mandatoryCount,
            int preferredCount,
            int unspecifiedCount,
            int metCount,
            int partialCount,
            int missingCount,
            int unverifiedCount,
            String classification,
            Short userLevel,
            Long skillId,
            boolean inInventory,
            boolean learningGoal,
            int priorityScore) {
    }

    public record TargetRoleCompatibility(String targetRole, int matchingJobs, int analyzedMatchingJobs,
            BigDecimal averageTechnicalScore, String note) {
    }

    public record GroupComparison(String label, int jobCount, int analyzedCount, BigDecimal averageTechnicalScore) {
    }
}
