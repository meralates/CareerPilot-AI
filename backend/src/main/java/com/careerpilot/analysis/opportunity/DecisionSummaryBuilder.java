package com.careerpilot.analysis.opportunity;

import com.careerpilot.analysis.EvidenceBasis;
import com.careerpilot.analysis.ExperienceRange;
import com.careerpilot.analysis.RequirementCategory;
import com.careerpilot.analysis.RequirementImportance;
import com.careerpilot.analysis.RequirementMatchStatus;
import com.careerpilot.analysis.dto.JobAnalysisResponse;
import com.careerpilot.analysis.dto.RequirementResponse;
import com.careerpilot.analysis.opportunity.OpportunityDtos.Decision;
import com.careerpilot.analysis.opportunity.OpportunityDtos.MandatoryStatus;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Kompakt karar özetini DETERMİNİSTİK üretir (AI yok): Strong Match / Consider Applying / Review Requirements / Low
 * Priority. Bu bir başvuru önceliğidir; yalnızca teknik puana bakmaz — zorunlu gereksinimleri ve uygunluk koşullarını
 * (deneyim yılı, eğitim, dil) birlikte değerlendirir. Alternatif ("A OR B") gereksinimler tek birim sayılır.
 */
final class DecisionSummaryBuilder {

    static final String STRONG = "STRONG_MATCH";
    static final String CONSIDER = "CONSIDER_APPLYING";
    static final String REVIEW = "REVIEW_REQUIREMENTS";
    static final String LOW = "LOW_PRIORITY";

    private static final BigDecimal STRONG_SCORE = new BigDecimal("75");
    private static final BigDecimal CONSIDER_SCORE = new BigDecimal("50");
    private static final BigDecimal LOW_SCORE = new BigDecimal("30");

    private DecisionSummaryBuilder() {
    }

    /** Alternatif grup (veya tek gereksinim) birimi. */
    private record Unit(String name, RequirementMatchStatus status, RequirementImportance importance,
            RequirementCategory category, EvidenceBasis basis) {
    }

    static Decision build(JobAnalysisResponse compat, Double professionalYears) {
        return build(compat, professionalYears, null);
    }

    static Decision build(JobAnalysisResponse compat, Double professionalYears, String jobText) {
        List<Unit> units = units(compat.requirements());
        List<Unit> mandatory = units.stream().filter(u -> u.importance() == RequirementImportance.MANDATORY).toList();
        int met = count(mandatory, RequirementMatchStatus.MET);
        int partial = count(mandatory, RequirementMatchStatus.PARTIAL);
        int missing = count(mandatory, RequirementMatchStatus.MISSING);
        int unverified = count(mandatory, RequirementMatchStatus.UNVERIFIED);
        MandatoryStatus status = new MandatoryStatus(mandatory.size(), met, partial, missing, unverified);

        int requiredYears = compat.requirements().stream()
                .filter(r -> r.category() == RequirementCategory.EXPERIENCE && r.importance() == RequirementImportance.MANDATORY)
                .map(r -> ExperienceRange.of(r.name(), r.description(), r.minimumLevel(), r.sourceEvidence(), jobText))
                .filter(java.util.Objects::nonNull)
                .mapToInt(ExperienceRange::minimum)
                .max().orElse(0);
        boolean hasYears = professionalYears != null;
        boolean largeExperienceGap = requiredYears >= 5 && hasYears && professionalYears < requiredYears - 1;
        boolean experienceIssue = compat.experienceEligibility() == RequirementMatchStatus.MISSING
                || compat.experienceEligibility() == RequirementMatchStatus.PARTIAL
                || (requiredYears >= 2 && hasYears && professionalYears < requiredYears - 1);
        boolean otherEligibilityMissing = compat.educationEligibility() == RequirementMatchStatus.MISSING
                || compat.languageEligibility() == RequirementMatchStatus.MISSING;

        BigDecimal score = compat.technicalScore();
        String recommendation;
        String reason;
        if (largeExperienceGap) {
            recommendation = LOW;
            reason = "The posting requires " + requiredYears + "+ years of experience, which is well above your recorded professional experience.";
        } else if (score == null) {
            recommendation = REVIEW;
            reason = "Not enough evidence could be checked to rate the technical match; review the requirements yourself.";
        } else if (score.compareTo(LOW_SCORE) < 0 || (!mandatory.isEmpty() && missing * 2 > mandatory.size())) {
            recommendation = LOW;
            reason = "Most mandatory requirements are not covered by your current profile.";
        } else if (experienceIssue || otherEligibilityMissing) {
            recommendation = REVIEW;
            reason = "Your technical match is reasonable, but a mandatory experience, education or language condition may not be met.";
        } else if (score.compareTo(STRONG_SCORE) >= 0 && missing == 0 && partial <= 1) {
            recommendation = STRONG;
            reason = "Strong technical match and no mandatory requirement is missing.";
        } else if (score.compareTo(CONSIDER_SCORE) >= 0 && missing <= 1) {
            recommendation = CONSIDER;
            reason = missing == 0 ? "Good technical match; a few requirements are only partly covered."
                    : "Good technical match with one mandatory requirement to address.";
        } else {
            recommendation = REVIEW;
            reason = "Several mandatory requirements are missing or only partly covered; review them before applying.";
        }

        return new Decision(recommendation, label(recommendation), reason, status, strengths(units),
                concerns(mandatory, requiredYears, professionalYears, compat, otherEligibilityMissing));
    }

    static String label(String recommendation) {
        return switch (recommendation) {
            case STRONG -> "Strong Match";
            case CONSIDER -> "Consider Applying";
            case LOW -> "Low Priority";
            default -> "Review Requirements";
        };
    }

    private static List<Unit> units(List<RequirementResponse> requirements) {
        Map<String, List<RequirementResponse>> groups = new LinkedHashMap<>();
        for (RequirementResponse r : requirements) {
            if (r.alternativeGroup() != null) {
                groups.computeIfAbsent(r.alternativeGroup(), k -> new ArrayList<>()).add(r);
            }
        }
        List<Unit> units = new ArrayList<>();
        List<String> done = new ArrayList<>();
        for (RequirementResponse r : requirements) {
            List<RequirementResponse> members = r.alternativeGroup() == null ? null : groups.get(r.alternativeGroup());
            if (members == null || members.size() < 2) {
                units.add(new Unit(r.name(), r.matchStatus(), r.importance(), r.category(), r.evidenceBasis()));
                continue;
            }
            if (done.contains(r.alternativeGroup())) {
                continue;
            }
            done.add(r.alternativeGroup());
            RequirementResponse best = members.stream().max(java.util.Comparator.comparingInt(m -> rank(m.matchStatus()))).orElse(r);
            RequirementImportance importance = members.stream().map(RequirementResponse::importance)
                    .min(java.util.Comparator.comparingInt(DecisionSummaryBuilder::importanceRank)).orElse(r.importance());
            String name = String.join(" / ", members.stream().map(RequirementResponse::name).toList());
            units.add(new Unit(name, best.matchStatus(), importance, best.category(), best.evidenceBasis()));
        }
        return units;
    }

    private static List<String> strengths(List<Unit> units) {
        List<String> out = new ArrayList<>();
        units.stream().filter(u -> u.status() == RequirementMatchStatus.MET && u.importance() == RequirementImportance.MANDATORY
                && u.category() == RequirementCategory.SKILL).forEach(u -> add(out, u));
        units.stream().filter(u -> u.status() == RequirementMatchStatus.MET && u.category() == RequirementCategory.SKILL)
                .forEach(u -> add(out, u));
        return out.stream().limit(3).toList();
    }

    private static void add(List<String> out, Unit u) {
        String text = u.name() + (u.basis() == EvidenceBasis.SELF_RATED ? " (self-rated)" : "");
        if (!out.contains(text)) {
            out.add(text);
        }
    }

    private static List<String> concerns(List<Unit> mandatory, int requiredYears, Double years, JobAnalysisResponse compat,
            boolean otherEligibilityMissing) {
        List<String> out = new ArrayList<>();
        if (requiredYears > 0 && years != null && years < requiredYears - 1) {
            out.add("Requires " + requiredYears + "+ years of experience; your recorded professional experience is about "
                    + (years == Math.floor(years) ? String.valueOf(years.intValue()) : String.format(java.util.Locale.ROOT, "%.1f", years))
                    + " years.");
        }
        for (Unit u : mandatory) {
            if (u.category() == RequirementCategory.EXPERIENCE) {
                continue;
            }
            if (u.status() == RequirementMatchStatus.MISSING) {
                out.add("Mandatory requirement not covered: " + u.name());
            } else if (u.status() == RequirementMatchStatus.PARTIAL) {
                out.add("Only partly covered: " + u.name() + (u.basis() == EvidenceBasis.RELATED ? " (related experience only)" : ""));
            }
        }
        if (otherEligibilityMissing) {
            out.add("A mandatory education or language requirement does not appear to be met.");
        }
        return out.stream().limit(4).toList();
    }

    private static int count(List<Unit> units, RequirementMatchStatus status) {
        return (int) units.stream().filter(u -> u.status() == status).count();
    }

    private static int rank(RequirementMatchStatus s) {
        return switch (s) {
            case MET -> 3;
            case PARTIAL -> 2;
            case MISSING -> 1;
            case UNVERIFIED -> 0;
        };
    }

    private static int importanceRank(RequirementImportance i) {
        return switch (i) {
            case MANDATORY -> 0;
            case PREFERRED -> 1;
            case UNSPECIFIED -> 2;
        };
    }
}
