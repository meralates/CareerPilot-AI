package com.careerpilot.ai.schema;

import com.careerpilot.ai.schema.JobRequirementExtractionResult.RawJobRequirementItem;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/** {@link com.careerpilot.ai.prompt.OpportunityAnalysisPromptV1}'in ham (doğrulanmamış) JSON karşılığı. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OpportunityAnalysisResult(
        RawJob job,
        List<RawJobRequirementItem> requirements,
        String assessment,
        RawCvStrategy cvStrategy,
        List<RawProject> projects,
        List<RawAction> nextActions) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RawJob(String company, String jobTitle, String location, String workModel, String employmentType,
            String seniority, String experienceRequirements, String applicationDeadline,
            List<String> technicalRequirements) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RawCvStrategy(String currentCvFocus, String targetFocus, Boolean needsTailoredCv, String recommendation,
            List<RawExperience> experiencesToHighlight, RawSummary professionalSummary,
            List<RawSkillChange> technicalSkillsChanges, List<RawWording> wordingExamples) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RawExperience(String title, String reason, String evidence) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RawSummary(String current, String suggested, String rationale, String evidence) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RawSkillChange(String action, String skill, String rationale) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RawWording(String current, String suggested, String rationale) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RawProject(String name, String relevance, List<String> technologies, List<String> contributionsToEmphasize) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RawAction(String priority, String type, String text, String skill) {
    }
}
