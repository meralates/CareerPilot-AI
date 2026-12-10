package com.careerpilot.analysis;

import com.careerpilot.analysis.dto.JobAnalysisResponse;
import com.careerpilot.analysis.dto.RequirementResponse;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Yetkinlik talebinin ortak hesabı: her ilan bir yetkinliği en fazla bir kez sayar (en önemli kayıt kazanır) ve
 * başka bir alternatifi karşılanan ("A OR B") gereksinim boşluk sayılmaz.
 */
final class SkillDemandAggregator {

    static final Set<RequirementMatchStatus> GAP = Set.of(RequirementMatchStatus.MISSING, RequirementMatchStatus.PARTIAL);

    private SkillDemandAggregator() {
    }

    /** normalizedName → sayaçlar. */
    static Map<String, Agg> skills(Collection<JobAnalysisResponse> analyses) {
        Map<String, Agg> skills = new LinkedHashMap<>();
        for (JobAnalysisResponse analysis : analyses) {
            Map<String, RequirementResponse> perPosting = new LinkedHashMap<>();
            for (RequirementResponse r : analysis.requirements()) {
                String normalized = TechnologyNormalizer.normalize(r.name());
                if (normalized.isEmpty() || r.category() != RequirementCategory.SKILL || r.coveredByAlternative()) {
                    continue;
                }
                perPosting.merge(normalized, r, (a, b) -> rank(b.importance()) < rank(a.importance()) ? b : a);
            }
            perPosting.forEach((k, r) -> skills.computeIfAbsent(k, x -> new Agg(r.name(), r.category())).add(r));
        }
        return skills;
    }

    private static int rank(RequirementImportance i) {
        return switch (i) {
            case MANDATORY -> 0;
            case PREFERRED -> 1;
            case UNSPECIFIED -> 2;
        };
    }

    static final class Agg {
        final String name;
        final RequirementCategory category;
        int jobCount;
        int mandatory;
        int preferred;
        int unspecified;
        int mandatoryGap;
        int met;
        int partial;
        int missing;
        int unverified;

        Agg(String name, RequirementCategory category) {
            this.name = name.trim();
            this.category = category;
        }

        void add(RequirementResponse r) {
            jobCount++;
            switch (r.importance()) {
                case MANDATORY -> mandatory++;
                case PREFERRED -> preferred++;
                case UNSPECIFIED -> unspecified++;
            }
            switch (r.matchStatus()) {
                case MET -> met++;
                case PARTIAL -> partial++;
                case MISSING -> missing++;
                case UNVERIFIED -> unverified++;
            }
            if (r.importance() == RequirementImportance.MANDATORY && GAP.contains(r.matchStatus())) {
                mandatoryGap++;
            }
        }

        int gap() {
            return partial + missing;
        }
    }
}
