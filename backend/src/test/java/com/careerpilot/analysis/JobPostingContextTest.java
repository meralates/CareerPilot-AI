package com.careerpilot.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Kurgusal ilan: avantaj, eğitim, sertifika ve şirket tanıtımı bağlamı gereksinim sayılmaz. */
class JobPostingContextTest {

    private static final String TEXT = """
            Globex is a consulting firm working with Terraform partners.
            We are looking for a developer to build services.Key Responsibilities
            Develop backend services with Java
            Qualifications
            Knowledge of messaging systems such as Kafka or ActiveMQ
            Experience with .NET and ASP.NET Core
            Why Globex?

            Remote working
            Opportunity to get company paid Professional Certificates (Google Cloud Platform, Confluent Kafka, etc)
            Access to Online Training Platforms (Udemy, A Cloud Guru, etc.)
            Python workshops every Friday
            """;

    @Test
    void keepsRequirementsAndMasksCompanyBenefitAndTrainingText() {
        String kept = JobPostingContext.requirementText(TEXT);

        assertThat(kept).hasSameSizeAs(TEXT)
                .contains("Java", "Kafka or ActiveMQ", ".NET and ASP.NET Core")
                .doesNotContain("Google Cloud", "Confluent", "Udemy", "Python", "Terraform");
    }

    @Test
    void aBenefitSentenceOutsideAnyHeadingIsAlsoMasked() {
        String kept = JobPostingContext.requirementText(
                "You will write Java. We offer company paid certificates for Kubernetes. Docker is required.");

        assertThat(kept).contains("Java", "Docker is required").doesNotContain("Kubernetes");
    }

    @Test
    void aRequirementHeadingAfterBenefitsIsReadAgain() {
        String kept = JobPostingContext.requirementText("Benefits\nAWS vouchers\nRequirements:\nReact experience");

        assertThat(kept).contains("React").doesNotContain("AWS");
    }
}
