package com.careerpilot.analysis.dto;

import com.careerpilot.analysis.Priority;
import com.careerpilot.analysis.RecommendationCategory;

/**
 * CV Optimizer'ın tek bir önerisi (FR-09). JPA entity'si yoktur — doğrulanmış liste doğrudan
 * JSON olarak {@code Preparation.content}'e serileştirilir ve API yanıtında aynı şekliyle
 * döner (bkz. {@code CvOptimizationService}, {@code ResumeParseResult.extractedData} ile aynı desen).
 */
public record RecommendationResponse(
        RecommendationCategory category,
        String title,
        String currentPhrasing,
        String suggestedPhrasing,
        String rationale,
        Priority priority,
        String evidence) {
}
