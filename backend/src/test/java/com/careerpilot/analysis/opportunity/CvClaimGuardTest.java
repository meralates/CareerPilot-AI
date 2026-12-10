package com.careerpilot.analysis.opportunity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Desteksiz teknoloji / unvan / mimari iddiaları (yalnızca belirli kelimeler değil). */
class CvClaimGuardTest {

    private static final String PROFILE = "intern. built react native screens and a java api with spring boot. "
            + "technical skills: react native — level 3/5, java — level 4/5.";

    @Test
    void reactNativeIsNotAReactWebClaim() {
        assertThat(CvClaimGuard.unsupported("Built React web applications.", PROFILE)).isTrue();
        assertThat(CvClaimGuard.unsupported("Built React Native screens for a mobile app.", PROFILE)).isFalse();
    }

    @Test
    void titlesAndArchitectureClaimsNeedProfileEvidence() {
        assertThat(CvClaimGuard.unsupported("Senior backend engineer.", PROFILE)).isTrue();
        assertThat(CvClaimGuard.unsupported("Designed microservices for payments.", PROFILE)).isTrue();
        assertThat(CvClaimGuard.unsupported("Built scalable systems.", PROFILE)).isTrue();
        assertThat(CvClaimGuard.unsupported("Built a Java API with Spring Boot.", PROFILE)).isFalse();
        assertThat(CvClaimGuard.unsupported("Senior engineer.", PROFILE + " senior engineer at acme.")).isFalse();
    }

    @Test
    void anUnheldTitleInAnAssessmentIsDetectedButJobTechnologiesAreAllowed() {
        assertThat(CvClaimGuard.claimsUnheldTitle("As a senior engineer you fit.", PROFILE)).isTrue();
        assertThat(CvClaimGuard.claimsUnheldTitle("The role needs Kubernetes, which you do not list.", PROFILE)).isFalse();
    }
}
