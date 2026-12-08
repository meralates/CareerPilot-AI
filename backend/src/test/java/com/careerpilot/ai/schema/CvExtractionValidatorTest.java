package com.careerpilot.ai.schema;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerpilot.ai.AiResponseValidationException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class CvExtractionValidatorTest {

    private final CvExtractionValidator validator = new CvExtractionValidator(new ObjectMapper());

    @Test
    void parsesAWellFormedResponse() {
        String json = """
                {
                  "education": [ { "institution": "MIT", "degree": "BSc" } ],
                  "workExperience": [ { "company": "Acme", "title": "Backend Engineer", "employmentType": "FULL_TIME", "current": true } ],
                  "internships": [],
                  "technicalSkills": [ { "name": "Java", "category": "Language", "evidence": "5 years of Java" } ],
                  "projects": [],
                  "certifications": [],
                  "languages": [ { "name": "English", "proficiency": "FLUENT" } ]
                }
                """;

        CvExtractionResult result = validator.parseAndValidate(json);

        assertThat(result.education()).hasSize(1);
        assertThat(result.education().get(0).institution()).isEqualTo("MIT");
        assertThat(result.workExperience()).hasSize(1);
        assertThat(result.technicalSkills()).hasSize(1);
        assertThat(result.languages()).hasSize(1);
    }

    @Test
    void rejectsMalformedJson() {
        assertThatThrownBy(() -> validator.parseAndValidate("{ not valid json"))
                .isInstanceOf(AiResponseValidationException.class);
    }

    @Test
    void rejectsEmptyResponseBody() {
        assertThatThrownBy(() -> validator.parseAndValidate(""))
                .isInstanceOf(AiResponseValidationException.class);
    }

    @Test
    void missingCategoriesDefaultToEmptyListsRatherThanNull() {
        CvExtractionResult result = validator.parseAndValidate("{}");

        assertThat(result.education()).isEmpty();
        assertThat(result.workExperience()).isEmpty();
        assertThat(result.internships()).isEmpty();
        assertThat(result.technicalSkills()).isEmpty();
        assertThat(result.projects()).isEmpty();
        assertThat(result.certifications()).isEmpty();
        assertThat(result.languages()).isEmpty();
    }

    @Test
    void dropsItemsMissingTheirKeyIdentifyingField() {
        String json = """
                {
                  "education": [ { "degree": "BSc" }, { "institution": "MIT" } ],
                  "technicalSkills": [ { "category": "Language" }, { "name": "Java" } ]
                }
                """;

        CvExtractionResult result = validator.parseAndValidate(json);

        assertThat(result.education()).hasSize(1);
        assertThat(result.education().get(0).institution()).isEqualTo("MIT");
        assertThat(result.technicalSkills()).hasSize(1);
        assertThat(result.technicalSkills().get(0).name()).isEqualTo("Java");
    }

    @Test
    void capsOversizedListsToPreventAbuse() {
        StringBuilder skills = new StringBuilder("{\"technicalSkills\": [");
        for (int i = 0; i < 80; i++) {
            if (i > 0) {
                skills.append(",");
            }
            skills.append("{\"name\": \"Skill").append(i).append("\"}");
        }
        skills.append("]}");

        CvExtractionResult result = validator.parseAndValidate(skills.toString());

        assertThat(result.technicalSkills()).hasSize(50);
    }

    @Test
    void ignoresUnknownTopLevelFieldsInsteadOfFailing() {
        String json = """
                {
                  "education": [],
                  "somethingUnexpected": "should be ignored",
                  "contactInfo": { "email": "should-not-exist-in-schema@example.com" }
                }
                """;

        CvExtractionResult result = validator.parseAndValidate(json);

        assertThat(result.education()).isEmpty();
    }
}
