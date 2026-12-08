package com.careerpilot.roadmap.dto;

import java.util.List;

/**
 * Bir ayın betimsel içeriği (FR-07) — "practical tasks" hariç (onlar ayrı {@code RoadmapTask}
 * satırlarıdır). Bu, doğrudan JSON olarak {@code Roadmap.content}'e serileştirilen dahili
 * saklama biçimidir (bkz. {@code RecommendationResponse}/{@code StudyTopicResponse}, aynı desen).
 */
public record MonthContentResponse(
        int monthIndex,
        String objective,
        List<String> prioritySkills,
        List<String> technicalSubtopics,
        List<String> suggestedPortfolioProjects,
        List<String> completionCriteria,
        String skillGapRationale) {
}
