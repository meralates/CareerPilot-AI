package com.careerpilot.analysis;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * "Docker OR Kubernetes" gibi alternatif gereksinimler: aynı {@code alternativeGroup} etiketini taşıyan gereksinimler
 * TEK birim sayılır ve birimin durumu en iyi üyenin durumudur (MET &gt; PARTIAL &gt; MISSING; UNVERIFIED yalnızca
 * hiç değerlendirilebilen üye yoksa). "AND" gereksinimleri ayrı (etiketsiz) kalır ve ayrı ayrı değerlendirilir.
 */
public final class AlternativeGroups {

    private AlternativeGroups() {
    }

    /** Etiketli gereksinimleri gruplara ayırır; yalnızca ≥ 2 üyeli etiketler grup sayılır (tek üyeli etiket yok sayılır). */
    public static Map<String, List<Requirement>> groups(List<Requirement> requirements) {
        Map<String, List<Requirement>> byLabel = new LinkedHashMap<>();
        for (Requirement r : requirements) {
            if (r.getAlternativeGroup() != null && !r.getAlternativeGroup().isBlank()) {
                byLabel.computeIfAbsent(r.getAlternativeGroup(), k -> new java.util.ArrayList<>()).add(r);
            }
        }
        byLabel.values().removeIf(members -> members.size() < 2);
        return byLabel;
    }

    /** Grubun en iyi durumu; değerlendirilebilen üye yoksa UNVERIFIED. */
    public static RequirementMatchStatus bestStatus(List<Requirement> members) {
        RequirementMatchStatus best = RequirementMatchStatus.UNVERIFIED;
        for (Requirement m : members) {
            if (rank(m.getMatchStatus()) > rank(best)) {
                best = m.getMatchStatus();
            }
        }
        return best;
    }

    /** Aynı gruptaki başka bir alternatif daha iyi karşıladığı için "boşluk" sayılmayacak gereksinimler. */
    public static Set<Requirement> covered(List<Requirement> requirements) {
        Set<Requirement> covered = Collections.newSetFromMap(new IdentityHashMap<>());
        for (List<Requirement> members : groups(requirements).values()) {
            RequirementMatchStatus best = bestStatus(members);
            if (best == RequirementMatchStatus.UNVERIFIED) {
                continue;
            }
            for (Requirement m : members) {
                if (m.getMatchStatus() != RequirementMatchStatus.UNVERIFIED && rank(m.getMatchStatus()) < rank(best)) {
                    covered.add(m);
                }
            }
        }
        return covered;
    }

    private static int rank(RequirementMatchStatus s) {
        return switch (s) {
            case MET -> 3;
            case PARTIAL -> 2;
            case MISSING -> 1;
            case UNVERIFIED -> 0;
        };
    }
}
