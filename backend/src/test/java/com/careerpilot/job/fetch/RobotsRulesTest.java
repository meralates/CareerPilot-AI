package com.careerpilot.job.fetch;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RobotsRulesTest {

    private static final String AGENT = "CareerPilotAI-JobReader";

    @Test
    void emptyOrMissingRulesAllow() {
        assertThat(RobotsRules.isAllowed("", AGENT, "/jobs/1")).isTrue();
        assertThat(RobotsRules.isAllowed("User-agent: *\nDisallow:", AGENT, "/jobs/1")).isTrue();
    }

    @Test
    void wildcardGroupDisallowsPrefix() {
        String txt = "User-agent: *\nDisallow: /jobs/\nAllow: /jobs/public/";
        assertThat(RobotsRules.isAllowed(txt, AGENT, "/jobs/123")).isFalse();
        assertThat(RobotsRules.isAllowed(txt, AGENT, "/jobs/public/9")).isTrue(); // en uzun eşleşme: Allow
        assertThat(RobotsRules.isAllowed(txt, AGENT, "/about")).isTrue();
    }

    @Test
    void specificGroupOverridesWildcard() {
        String txt = "User-agent: *\nDisallow: /\n\nUser-agent: CareerPilotAI-JobReader\nAllow: /";
        assertThat(RobotsRules.isAllowed(txt, AGENT, "/jobs/1")).isTrue();
        assertThat(RobotsRules.isAllowed("User-agent: careerpilotai\nDisallow: /", AGENT, "/x")).isFalse();
    }

    @Test
    void supportsWildcardsEndAnchorQueriesAndComments() {
        String txt = "User-agent: * # all bots\nDisallow: /*?session=\nDisallow: /*.pdf$";
        assertThat(RobotsRules.isAllowed(txt, AGENT, "/jobs/1?session=abc")).isFalse();
        assertThat(RobotsRules.isAllowed(txt, AGENT, "/files/cv.pdf")).isFalse();
        assertThat(RobotsRules.isAllowed(txt, AGENT, "/files/cv.pdf.html")).isTrue();
        assertThat(RobotsRules.isAllowed(txt, AGENT, "/jobs/1")).isTrue();
    }

    @Test
    void disallowAllBlocksEverything() {
        assertThat(RobotsRules.isAllowed("User-agent: *\nDisallow: /", AGENT, "/")).isFalse();
    }
}
