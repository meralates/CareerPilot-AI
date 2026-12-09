package com.careerpilot.analysis.opportunity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Gerçek model çıktısında görülen şişirme ("high-scale", "Proficient") örnekleri için deterministik koruma. */
class InflatedClaimsGuardTest {

    private static final String CV = "backend engineer with 7 years of experience building java and spring boot services. "
            + "built the internal order tracking api in c# with asp.net core 8.";

    @Test
    void qualifiersMissingFromTheProfileAreRejected() {
        assertThat(OpportunityAnalysisService.inflatesClaims("Backend engineer with 7 years in high-scale logistics systems.", CV)).isTrue();
        assertThat(OpportunityAnalysisService.inflatesClaims("Proficient in C#/.NET and Java/Spring.", CV)).isTrue();
        assertThat(OpportunityAnalysisService.inflatesClaims("A proven track record of delivery.", CV)).isTrue();
    }

    @Test
    void plainRestatementsAndQualifiersPresentInTheProfileAreAccepted() {
        assertThat(OpportunityAnalysisService.inflatesClaims("Backend engineer with 7 years of experience in Java, Spring Boot and one C# ASP.NET Core API.", CV)).isFalse();
        assertThat(OpportunityAnalysisService.inflatesClaims("Extensive Java work", CV + " extensive java work.")).isFalse();
    }
}
