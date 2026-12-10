package com.careerpilot.analysis;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * FR-04'teki deterministik puanlama formülünü uygular. AI yalnızca her gereksinim için nitel bir
 * {@link RequirementMatchStatus} üretir — ağırlık ({@code Requirement.weight}, zorunlu=2/diğer=1)
 * ve puan hesabı tamamen burada, backend'de yapılır.
 *
 * <p>Technical Match Score, {@code SKILL}/{@code CERTIFICATION}/{@code SOFT_SKILL} kategorilerini
 * kapsar. {@code EXPERIENCE}/{@code EDUCATION}/{@code LANGUAGE} bu puana karışmaz; onlar için ayrı
 * bir "eligibility" (o kategorideki zorunlu gereksinimlerin en kötü durumu) hesaplanır — hiç
 * zorunlu gereksinim yoksa null (uygulanamaz, uydurulmaz).
 *
 * <p>{@code UNVERIFIED} gereksinimler puan hesabından (hem pay hem payda) tamamen ayrı tutulur —
 * yeterli kanıt yoksa yanıltıcı bir puana karışmazlar. Coverage Rate, teknik gereksinimlerin kaçının
 * değerlendirilebildiğini (UNVERIFIED olmadığını) gösterir.
 */
public final class TechnicalScoreCalculator {

    /** Paket-görünür: {@code BulkJobAnalysisService} de "teknoloji/yetkinlik" kapsamını (FR-06)
     * burayla birebir aynı tutmak için bu sabiti yeniden kullanır. */
    static final Set<RequirementCategory> TECHNICAL_CATEGORIES =
            Set.of(RequirementCategory.SKILL, RequirementCategory.CERTIFICATION, RequirementCategory.SOFT_SKILL);

    private static final int SCALE = 2;

    private TechnicalScoreCalculator() {
    }

    public static ScoringResult calculate(List<Requirement> requirements) {
        BigDecimal evaluatedWeightTotal = BigDecimal.ZERO;
        BigDecimal matchedWeightTotal = BigDecimal.ZERO;
        int technicalTotal = 0;
        int technicalEvaluated = 0;

        // Alternatif gruplar ("A OR B") tek birim sayılır: ağırlık = en yüksek üye ağırlığı, durum = en iyi üye.
        Map<String, List<Requirement>> groups = AlternativeGroups.groups(requirements);
        Set<String> countedGroups = new HashSet<>();
        for (Requirement requirement : requirements) {
            if (!TECHNICAL_CATEGORIES.contains(requirement.getCategory())) {
                continue;
            }
            BigDecimal weight = requirement.getWeight();
            RequirementMatchStatus status = requirement.getMatchStatus();
            List<Requirement> members = groups.get(requirement.getAlternativeGroup());
            if (members != null) {
                if (!countedGroups.add(requirement.getAlternativeGroup())) {
                    continue;
                }
                status = AlternativeGroups.bestStatus(members);
                weight = members.stream().map(Requirement::getWeight).max(BigDecimal::compareTo).orElse(weight);
            }
            technicalTotal++;
            if (status == RequirementMatchStatus.UNVERIFIED) {
                continue;
            }
            technicalEvaluated++;
            evaluatedWeightTotal = evaluatedWeightTotal.add(weight);
            matchedWeightTotal = matchedWeightTotal.add(weight.multiply(coefficient(status)));
        }

        BigDecimal technicalScore = evaluatedWeightTotal.compareTo(BigDecimal.ZERO) == 0
                ? null
                : matchedWeightTotal
                        .multiply(BigDecimal.valueOf(100))
                        .divide(evaluatedWeightTotal, SCALE, RoundingMode.HALF_UP);

        BigDecimal coverageRate = technicalTotal == 0
                ? null
                : BigDecimal.valueOf(technicalEvaluated)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(technicalTotal), SCALE, RoundingMode.HALF_UP);

        return new ScoringResult(
                technicalScore,
                coverageRate,
                mandatoryEligibility(requirements, RequirementCategory.EXPERIENCE),
                mandatoryEligibility(requirements, RequirementCategory.EDUCATION),
                mandatoryEligibility(requirements, RequirementCategory.LANGUAGE));
    }

    /** O kategorideki zorunlu gereksinimlerin en kötü durumu (MISSING &gt; PARTIAL &gt; UNVERIFIED &gt; MET).
     * Zorunlu gereksinim yoksa null — bu kategori için uygulanabilir bir koşul yok. */
    private static RequirementMatchStatus mandatoryEligibility(List<Requirement> requirements, RequirementCategory category) {
        List<RequirementMatchStatus> mandatoryStatuses = requirements.stream()
                .filter(r -> r.getCategory() == category && r.getImportance() == RequirementImportance.MANDATORY)
                .map(Requirement::getMatchStatus)
                .toList();
        if (mandatoryStatuses.isEmpty()) {
            return null;
        }
        if (mandatoryStatuses.contains(RequirementMatchStatus.MISSING)) {
            return RequirementMatchStatus.MISSING;
        }
        if (mandatoryStatuses.contains(RequirementMatchStatus.PARTIAL)) {
            return RequirementMatchStatus.PARTIAL;
        }
        if (mandatoryStatuses.contains(RequirementMatchStatus.UNVERIFIED)) {
            return RequirementMatchStatus.UNVERIFIED;
        }
        return RequirementMatchStatus.MET;
    }

    private static BigDecimal coefficient(RequirementMatchStatus matchStatus) {
        return switch (matchStatus) {
            case MET -> BigDecimal.ONE;
            case PARTIAL -> new BigDecimal("0.5");
            case MISSING -> BigDecimal.ZERO;
            case UNVERIFIED -> throw new IllegalArgumentException("UNVERIFIED must be excluded before scoring");
        };
    }
}
