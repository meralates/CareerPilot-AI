package com.careerpilot.ai.schema;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerpilot.ai.AiResponseValidationException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

/** {@link RoadmapValidator}'ın ay doğrulama kurallarını (FR-07) kapsar — bkz. {@code
 * CvExtractionValidatorTest}, aynı desen. */
class RoadmapValidatorTest {

    private final RoadmapValidator validator = new RoadmapValidator(new ObjectMapper());

    @Test
    void parsesAWellFormedSixMonthPlan() {
        String json = """
                {
                  "months": [
                    { "monthIndex": 1, "objective": "Foundations", "prioritySkills": ["Java"],
                      "technicalSubtopics": ["Collections"], "practicalTasks": [
                        { "description": "Build a REST API", "relatedSkillName": "Java", "relatedProjectName": null } ],
                      "suggestedPortfolioProjects": ["URL shortener"], "completionCriteria": ["Can explain the task"],
                      "skillGapRationale": "Needs stronger fundamentals" }
                  ]
                }
                """;

        RoadmapExtractionResult result = validator.parseAndValidate(json);

        assertThat(result.months()).hasSize(1);
        assertThat(result.months().get(0).objective()).isEqualTo("Foundations");
        assertThat(result.months().get(0).practicalTasks()).hasSize(1);
    }

    @Test
    void rejectsMalformedJson() {
        assertThatThrownBy(() -> validator.parseAndValidate("{ not valid json"))
                .isInstanceOf(AiResponseValidationException.class);
    }

    @Test
    void monthsMissingObjectiveOrMonthIndexAreDropped() {
        String json = """
                {
                  "months": [
                    { "monthIndex": 1, "objective": null, "prioritySkills": [], "technicalSubtopics": [],
                      "practicalTasks": [], "suggestedPortfolioProjects": [], "completionCriteria": [] },
                    { "monthIndex": null, "objective": "Missing index", "prioritySkills": [], "technicalSubtopics": [],
                      "practicalTasks": [], "suggestedPortfolioProjects": [], "completionCriteria": [] },
                    { "monthIndex": 2, "objective": "Valid month", "prioritySkills": [], "technicalSubtopics": [],
                      "practicalTasks": [], "suggestedPortfolioProjects": [], "completionCriteria": [] }
                  ]
                }
                """;

        RoadmapExtractionResult result = validator.parseAndValidate(json);

        assertThat(result.months()).hasSize(1);
        assertThat(result.months().get(0).monthIndex()).isEqualTo(2);
    }

    @Test
    void monthIndexOutsideOneToSixIsDropped() {
        String json = """
                {
                  "months": [
                    { "monthIndex": 0, "objective": "Too low", "prioritySkills": [], "technicalSubtopics": [],
                      "practicalTasks": [], "suggestedPortfolioProjects": [], "completionCriteria": [] },
                    { "monthIndex": 7, "objective": "Too high", "prioritySkills": [], "technicalSubtopics": [],
                      "practicalTasks": [], "suggestedPortfolioProjects": [], "completionCriteria": [] },
                    { "monthIndex": 6, "objective": "Valid", "prioritySkills": [], "technicalSubtopics": [],
                      "practicalTasks": [], "suggestedPortfolioProjects": [], "completionCriteria": [] }
                  ]
                }
                """;

        RoadmapExtractionResult result = validator.parseAndValidate(json);

        assertThat(result.months()).hasSize(1);
        assertThat(result.months().get(0).monthIndex()).isEqualTo(6);
    }

    @Test
    void duplicateMonthIndexKeepsOnlyTheFirstOccurrence() {
        String json = """
                {
                  "months": [
                    { "monthIndex": 1, "objective": "First", "prioritySkills": [], "technicalSubtopics": [],
                      "practicalTasks": [], "suggestedPortfolioProjects": [], "completionCriteria": [] },
                    { "monthIndex": 1, "objective": "Duplicate", "prioritySkills": [], "technicalSubtopics": [],
                      "practicalTasks": [], "suggestedPortfolioProjects": [], "completionCriteria": [] }
                  ]
                }
                """;

        RoadmapExtractionResult result = validator.parseAndValidate(json);

        assertThat(result.months()).hasSize(1);
        assertThat(result.months().get(0).objective()).isEqualTo("First");
    }

    @Test
    void monthsAreSortedByMonthIndexRegardlessOfInputOrder() {
        String json = """
                {
                  "months": [
                    { "monthIndex": 3, "objective": "Third", "prioritySkills": [], "technicalSubtopics": [],
                      "practicalTasks": [], "suggestedPortfolioProjects": [], "completionCriteria": [] },
                    { "monthIndex": 1, "objective": "First", "prioritySkills": [], "technicalSubtopics": [],
                      "practicalTasks": [], "suggestedPortfolioProjects": [], "completionCriteria": [] }
                  ]
                }
                """;

        RoadmapExtractionResult result = validator.parseAndValidate(json);

        assertThat(result.months()).extracting(m -> m.monthIndex()).containsExactly(1, 3);
    }

    @Test
    void practicalTasksMissingDescriptionAreDropped() {
        String json = """
                {
                  "months": [
                    { "monthIndex": 1, "objective": "Foundations", "prioritySkills": [], "technicalSubtopics": [],
                      "practicalTasks": [
                        { "description": "", "relatedSkillName": null, "relatedProjectName": null },
                        { "description": "Valid task", "relatedSkillName": null, "relatedProjectName": null }
                      ], "suggestedPortfolioProjects": [], "completionCriteria": [] }
                  ]
                }
                """;

        RoadmapExtractionResult result = validator.parseAndValidate(json);

        assertThat(result.months().get(0).practicalTasks()).hasSize(1);
        assertThat(result.months().get(0).practicalTasks().get(0).description()).isEqualTo("Valid task");
    }

    @Test
    void emptyMonthsListProducesNoError() {
        RoadmapExtractionResult result = validator.parseAndValidate("{ \"months\": [] }");

        assertThat(result.months()).isEmpty();
    }
}
