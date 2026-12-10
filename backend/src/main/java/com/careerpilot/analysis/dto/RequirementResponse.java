package com.careerpilot.analysis.dto;

import com.careerpilot.analysis.EvidenceBasis;
import com.careerpilot.analysis.Requirement;
import com.careerpilot.analysis.RequirementCategory;
import com.careerpilot.analysis.RequirementImportance;
import com.careerpilot.analysis.RequirementMatchStatus;
import java.math.BigDecimal;

public record RequirementResponse(
        Long id,
        RequirementCategory category,
        String name,
        String description,
        RequirementImportance importance,
        String minimumLevel,
        RequirementMatchStatus matchStatus,
        String sourceEvidence,
        String userEvidence,
        BigDecimal weight,
        String alternativeGroup,
        EvidenceBasis evidenceBasis,
        boolean coveredByAlternative) {

    public static RequirementResponse from(Requirement requirement) {
        return from(requirement, false);
    }

    /** {@code covered}: aynı alternatif gruptaki başka bir üye bunu daha iyi karşıladığı için eksiklik sayılmaz. */
    public static RequirementResponse from(Requirement requirement, boolean covered) {
        return new RequirementResponse(
                requirement.getId(),
                requirement.getCategory(),
                requirement.getName(),
                requirement.getRequirementText(),
                requirement.getImportance(),
                requirement.getMinimumLevel(),
                requirement.getMatchStatus(),
                requirement.getSourceEvidence(),
                requirement.getUserEvidence(),
                requirement.getWeight(),
                requirement.getAlternativeGroup(),
                requirement.getEvidenceBasis(),
                covered);
    }
}
