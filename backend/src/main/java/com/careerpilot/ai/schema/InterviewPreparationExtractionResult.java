package com.careerpilot.ai.schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/** {@link com.careerpilot.ai.prompt.InterviewPreparationPromptV1}'in beklediği JSON şeklinin
 * ham (henüz doğrulanmamış enum alanları string olan) Java karşılığı (FR-10). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record InterviewPreparationExtractionResult(List<RawStudyTopicItem> topics) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RawStudyTopicItem(
            String topic,
            List<String> subtopics,
            String priority,
            String reason,
            List<String> keyPoints,
            List<String> relevantProjects,
            String skillGap) {
    }
}
