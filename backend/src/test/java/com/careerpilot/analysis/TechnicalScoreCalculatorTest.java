package com.careerpilot.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * {@link TechnicalScoreCalculator}'ın deterministik puanlama formülünü (FR-04) doğrular — Spring
 * context'i gerektirmez, saf fonksiyon testi.
 */
class TechnicalScoreCalculatorTest {

    private static Requirement requirement(
            RequirementCategory category, RequirementImportance importance, RequirementMatchStatus matchStatus) {
        Requirement requirement = new Requirement();
        requirement.setCategory(category);
        requirement.setName(category + "-" + matchStatus);
        requirement.setRequirementText("test requirement");
        requirement.setImportance(importance);
        requirement.setMatchStatus(matchStatus);
        requirement.setWeight(importance == RequirementImportance.MANDATORY ? new BigDecimal("2.00") : new BigDecimal("1.00"));
        return requirement;
    }

    @Test
    void weightsMandatoryTwiceAsMuchAsPreferredWhenComputingTheTechnicalScore() {
        // 1 mandatory MET (2*1=2) + 1 preferred MISSING (1*0=0) -> 2 / (2+1) * 100 = 66.67
        List<Requirement> requirements = List.of(
                requirement(RequirementCategory.SKILL, RequirementImportance.MANDATORY, RequirementMatchStatus.MET),
                requirement(RequirementCategory.SKILL, RequirementImportance.PREFERRED, RequirementMatchStatus.MISSING));

        ScoringResult result = TechnicalScoreCalculator.calculate(requirements);

        assertThat(result.technicalScore()).isEqualByComparingTo("66.67");
        assertThat(result.coverageRate()).isEqualByComparingTo("100.00");
    }

    @Test
    void partialMatchCountsAsHalfCredit() {
        List<Requirement> requirements = List.of(
                requirement(RequirementCategory.SKILL, RequirementImportance.MANDATORY, RequirementMatchStatus.PARTIAL));

        ScoringResult result = TechnicalScoreCalculator.calculate(requirements);

        assertThat(result.technicalScore()).isEqualByComparingTo("50.00");
    }

    @Test
    void unverifiedSkillRequirementsAreExcludedFromBothScoreAndCoverageNumerator() {
        List<Requirement> requirements = List.of(
                requirement(RequirementCategory.SKILL, RequirementImportance.MANDATORY, RequirementMatchStatus.MET),
                requirement(RequirementCategory.SKILL, RequirementImportance.MANDATORY, RequirementMatchStatus.UNVERIFIED));

        ScoringResult result = TechnicalScoreCalculator.calculate(requirements);

        // Only the MET requirement is evaluable -> 2/2 * 100 = 100, not diluted by the unverified one.
        assertThat(result.technicalScore()).isEqualByComparingTo("100.00");
        // Coverage reflects that only 1 of the 2 technical requirements could be evaluated.
        assertThat(result.coverageRate()).isEqualByComparingTo("50.00");
    }

    @Test
    void noScoreIsProducedWhenNoTechnicalRequirementCanBeEvaluated() {
        List<Requirement> requirements = List.of(
                requirement(RequirementCategory.SKILL, RequirementImportance.MANDATORY, RequirementMatchStatus.UNVERIFIED));

        ScoringResult result = TechnicalScoreCalculator.calculate(requirements);

        assertThat(result.technicalScore()).isNull();
        assertThat(result.coverageRate()).isEqualByComparingTo("0.00");
    }

    @Test
    void certificationAndSoftSkillCategoriesContributeToTheTechnicalScoreTooButNotExperienceEducationOrLanguage() {
        List<Requirement> requirements = List.of(
                requirement(RequirementCategory.CERTIFICATION, RequirementImportance.PREFERRED, RequirementMatchStatus.MET),
                requirement(RequirementCategory.SOFT_SKILL, RequirementImportance.PREFERRED, RequirementMatchStatus.MISSING),
                requirement(RequirementCategory.EXPERIENCE, RequirementImportance.MANDATORY, RequirementMatchStatus.MISSING));

        ScoringResult result = TechnicalScoreCalculator.calculate(requirements);

        // Only CERTIFICATION + SOFT_SKILL feed the technical score: (1*1 + 1*0) / (1+1) * 100 = 50.
        assertThat(result.technicalScore()).isEqualByComparingTo("50.00");
        assertThat(result.coverageRate()).isEqualByComparingTo("100.00");
    }

    @Test
    void mandatoryExperienceRequirementNotMetIsReportedAsMissingEligibilitySeparateFromTheTechnicalScore() {
        List<Requirement> requirements = List.of(
                requirement(RequirementCategory.SKILL, RequirementImportance.MANDATORY, RequirementMatchStatus.MET),
                requirement(RequirementCategory.EXPERIENCE, RequirementImportance.MANDATORY, RequirementMatchStatus.MISSING));

        ScoringResult result = TechnicalScoreCalculator.calculate(requirements);

        // The technical score only reflects the SKILL requirement — a missing mandatory
        // experience requirement must never silently lower it.
        assertThat(result.technicalScore()).isEqualByComparingTo("100.00");
        assertThat(result.experienceEligibility()).isEqualTo(RequirementMatchStatus.MISSING);
    }

    @Test
    void eligibilityIsNullWhenACategoryHasNoMandatoryRequirementsAtAll() {
        List<Requirement> requirements = List.of(
                requirement(RequirementCategory.EDUCATION, RequirementImportance.PREFERRED, RequirementMatchStatus.MISSING));

        ScoringResult result = TechnicalScoreCalculator.calculate(requirements);

        assertThat(result.educationEligibility()).isNull();
    }

    /** Sprint 3E kapanış kontrolü: tercih edilen (PREFERRED) bir deneyim koşulu hiçbir zaman
     * zorunlu bir başvuru engeli gibi sunulmamalı — yalnızca MANDATORY koşullar eligibility'ye
     * katılır (bkz. {@code mandatoryEligibility}'nin filtresi). */
    @Test
    void preferredExperienceRequirementNeverActsAsAMandatoryEligibilityBlocker() {
        List<Requirement> requirements = List.of(
                requirement(RequirementCategory.EXPERIENCE, RequirementImportance.MANDATORY, RequirementMatchStatus.MET),
                requirement(RequirementCategory.EXPERIENCE, RequirementImportance.PREFERRED, RequirementMatchStatus.MISSING));

        ScoringResult result = TechnicalScoreCalculator.calculate(requirements);

        // The MANDATORY experience requirement is satisfied; a separate PREFERRED (nice-to-have)
        // experience requirement that is missing must never downgrade eligibility from MET.
        assertThat(result.experienceEligibility()).isEqualTo(RequirementMatchStatus.MET);
    }

    @Test
    void worstMandatoryStatusWinsWhenACategoryHasMultipleMandatoryRequirements() {
        List<Requirement> requirements = List.of(
                requirement(RequirementCategory.LANGUAGE, RequirementImportance.MANDATORY, RequirementMatchStatus.MET),
                requirement(RequirementCategory.LANGUAGE, RequirementImportance.MANDATORY, RequirementMatchStatus.PARTIAL));

        ScoringResult result = TechnicalScoreCalculator.calculate(requirements);

        assertThat(result.languageEligibility()).isEqualTo(RequirementMatchStatus.PARTIAL);
    }
}
