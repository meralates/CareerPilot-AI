package com.careerpilot.analysis;

import java.math.BigDecimal;

/**
 * {@link TechnicalScoreCalculator#calculate}'in deterministik çıktısı. {@code technicalScore}/
 * {@code coverageRate} yeterli kanıt yoksa (değerlendirilebilen hiçbir teknik gereksinim yoksa)
 * kasıtlı olarak null döner — yanıltıcı bir puan asla üretilmez (FR-04).
 */
public record ScoringResult(
        BigDecimal technicalScore,
        BigDecimal coverageRate,
        RequirementMatchStatus experienceEligibility,
        RequirementMatchStatus educationEligibility,
        RequirementMatchStatus languageEligibility) {
}
