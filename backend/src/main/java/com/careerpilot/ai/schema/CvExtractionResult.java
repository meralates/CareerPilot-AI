package com.careerpilot.ai.schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/** {@link com.careerpilot.ai.prompt.CvParsingPromptV1}'in beklediği JSON şeklinin Java karşılığı. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CvExtractionResult(
        List<EducationItem> education,
        List<WorkExperienceItem> workExperience,
        List<WorkExperienceItem> internships,
        List<SkillItem> technicalSkills,
        List<ProjectItem> projects,
        List<CertificationItem> certifications,
        List<LanguageItem> languages) {
}
