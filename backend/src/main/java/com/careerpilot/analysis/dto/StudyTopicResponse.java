package com.careerpilot.analysis.dto;

import com.careerpilot.analysis.Priority;
import java.util.List;

/**
 * Interview Preparation'daki tek bir çalışma başlığı (FR-10). JPA entity'si yoktur — doğrulanmış
 * liste doğrudan JSON olarak {@code Preparation.content}'e serileştirilir (bkz. {@code
 * RecommendationResponse}, aynı desen).
 */
public record StudyTopicResponse(
        String topic,
        List<String> subtopics,
        Priority priority,
        String reason,
        List<String> keyPoints,
        List<String> relevantProjects,
        String skillGap) {
}
