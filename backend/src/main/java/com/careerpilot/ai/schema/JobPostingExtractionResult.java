package com.careerpilot.ai.schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/** {@link com.careerpilot.ai.prompt.JobExtractionPromptV1}'in ham (doğrulanmamış) JSON karşılığı. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record JobPostingExtractionResult(
        String company,
        String jobTitle,
        String location,
        String workModel,
        String employmentType,
        String seniority,
        String experienceRequirements,
        String applicationDeadline,
        List<String> technicalRequirements,
        String source) {
}
