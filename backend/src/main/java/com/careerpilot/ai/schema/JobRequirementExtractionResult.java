package com.careerpilot.ai.schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/** {@link com.careerpilot.ai.prompt.JobAnalysisPromptV1}'in beklediği JSON şeklinin ham (henüz
 * doğrulanmamış enum alanları string olan) Java karşılığı. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record JobRequirementExtractionResult(List<RawJobRequirementItem> requirements) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RawJobRequirementItem(
            String category,
            String name,
            String description,
            String importance,
            String minimumLevel,
            String sourceEvidence,
            String matchStatus,
            String userEvidence,
            String alternativeGroup) {
    }
}
