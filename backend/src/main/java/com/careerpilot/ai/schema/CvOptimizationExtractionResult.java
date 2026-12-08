package com.careerpilot.ai.schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/** {@link com.careerpilot.ai.prompt.CvOptimizationPromptV1}'in beklediği JSON şeklinin ham
 * (henüz doğrulanmamış enum alanları string olan) Java karşılığı (FR-09). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CvOptimizationExtractionResult(List<RawRecommendationItem> recommendations) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RawRecommendationItem(
            String category,
            String title,
            String currentPhrasing,
            String suggestedPhrasing,
            String rationale,
            String priority,
            String evidence) {
    }
}
