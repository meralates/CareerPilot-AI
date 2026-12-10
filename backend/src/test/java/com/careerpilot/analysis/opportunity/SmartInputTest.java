package com.careerpilot.analysis.opportunity;

import static org.assertj.core.api.Assertions.assertThat;

import com.careerpilot.analysis.opportunity.OpportunityDtos.AnalyzeRequest;
import org.junit.jupiter.api.Test;

class SmartInputTest {

    private static AnalyzeRequest input(String v) {
        return new AnalyzeRequest(null, null, v, false);
    }

    @Test
    void aSingleTokenLinkIsAUrlAndEverythingElseIsText() {
        assertThat(SmartInput.resolve(input("  https://jobs.example.com/view/1  ")).url()).isEqualTo("https://jobs.example.com/view/1");
        assertThat(SmartInput.resolve(input("www.example.com/jobs/1")).url()).isEqualTo("https://www.example.com/jobs/1");
        var text = SmartInput.resolve(input("We are hiring. Apply at https://example.com/apply today."));
        assertThat(text.url()).isNull();
        assertThat(text.text()).contains("We are hiring");
    }

    @Test
    void onlyTrackingParametersAndFragmentsAreRemoved() {
        assertThat(SmartInput.clean("https://jobs.example.com/view?id=7&utm_source=a&utm_medium=b&fbclid=x&gh_jid=99#section"))
                .isEqualTo("https://jobs.example.com/view?id=7&gh_jid=99");
        assertThat(SmartInput.clean("https://jobs.example.com/view?utm_campaign=z")).isEqualTo("https://jobs.example.com/view");
    }

    @Test
    void linkedInHostsAreRecognisedIncludingSubdomains() {
        assertThat(SmartInput.isLinkedIn("https://www.linkedin.com/jobs/view/1")).isTrue();
        assertThat(SmartInput.isLinkedIn("https://de.linkedin.com/jobs/x")).isTrue();
        assertThat(SmartInput.isLinkedIn("https://notlinkedin.com/jobs")).isFalse();
        assertThat(SmartInput.isLinkedIn("https://example.com/linkedin.com")).isFalse();
    }

    @Test
    void legacySeparateFieldsStillWork() {
        var r = SmartInput.resolve(new AnalyzeRequest("https://x.example.com/a?utm_source=1", "pasted text", null, false));
        assertThat(r.url()).isEqualTo("https://x.example.com/a");
        assertThat(r.text()).isEqualTo("pasted text");
    }
}
