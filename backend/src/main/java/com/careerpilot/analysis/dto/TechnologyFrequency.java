package com.careerpilot.analysis.dto;

/**
 * Seçilen/analiz edilmiş ilanlar genelinde tek bir teknoloji/yetkinliğin görülme sıklığı ve
 * dağılımı (FR-06). {@code occurrenceCount}, bu teknolojinin kaç FARKLI ilanda geçtiğini sayar —
 * bir ilan içinde aynı teknoloji birden fazla gereksinimde geçse bile yalnızca bir kez sayılır
 * (bkz. {@code BulkJobAnalysisService}, en yüksek önem derecesine sahip olan temsilci seçilir).
 */
public record TechnologyFrequency(
        String name,
        int occurrenceCount,
        int mandatoryCount,
        int preferredCount,
        int unspecifiedCount,
        int metCount,
        int partialCount,
        int missingCount,
        int unverifiedCount) {

    /** Kişisel skill gap sıralaması için: MISSING + PARTIAL (UNVERIFIED hariç — kanıt yok, gap değil belirsiz). */
    public int gapCount() {
        return missingCount + partialCount;
    }
}
