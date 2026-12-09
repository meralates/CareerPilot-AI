package com.careerpilot.ai.schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/** {@link com.careerpilot.ai.prompt.RoadmapPromptV1}'in beklediği JSON şeklinin ham (henüz
 * doğrulanmamış) Java karşılığı (FR-07). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RoadmapExtractionResult(List<RawMonthlyPlanItem> months) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RawMonthlyPlanItem(
            Integer monthIndex,
            String objective,
            List<String> prioritySkills,
            List<String> technicalSubtopics,
            List<RawPracticalTaskItem> practicalTasks,
            List<String> suggestedPortfolioProjects,
            List<String> completionCriteria,
            String skillGapRationale) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RawPracticalTaskItem(
            String description,
            String relatedSkillName,
            String relatedProjectName,
            Integer weekInMonth,
            String priority) {
    }
}
