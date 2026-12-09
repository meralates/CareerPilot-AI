package com.careerpilot.ai.schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/** {@link com.careerpilot.ai.prompt.CareerReportPromptV1}'in beklediği JSON'un ham Java karşılığı. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CareerReportExtractionResult(
        ReportItem currentCareerPosition,
        List<ReportItem> strengths,
        List<ReportItem> prioritySkillGaps,
        List<ReportItem> recurringMandatoryRequirements,
        List<ReportItem> suitableTargetRoles,
        List<ReportItem> applicationStrategy,
        List<ReportItem> learningPriorities,
        List<ReportItem> nextActions,
        List<String> dataLimitations) {

    /** {@code title}: kısa başlık (ör. yetkinlik/rol adı); {@code detail}: açıklama/öneri; {@code evidence}: dayanak. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ReportItem(String title, String detail, String evidence) {
    }
}
