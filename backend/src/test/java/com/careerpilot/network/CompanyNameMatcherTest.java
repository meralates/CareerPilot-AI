package com.careerpilot.network;

import static org.assertj.core.api.Assertions.assertThat;

import com.careerpilot.network.CompanyNameMatcher.Confidence;
import org.junit.jupiter.api.Test;

class CompanyNameMatcherTest {

    @Test
    void normalizesCaseAccentsPunctuationAndLegalSuffixes() {
        assertThat(CompanyNameMatcher.normalize("  Acme Technologies, Inc. ")).isEqualTo("acme technologies");
        assertThat(CompanyNameMatcher.normalize("ACME-Technologies GmbH")).isEqualTo("acme technologies");
        assertThat(CompanyNameMatcher.normalize("Şirket İSTANBUL A.Ş.")).isEqualTo("sirket istanbul");
        assertThat(CompanyNameMatcher.normalize("Tom & Jerry Ltd")).isEqualTo("tom and jerry");
        assertThat(CompanyNameMatcher.normalize(null)).isEmpty();
    }

    @Test
    void exactPossibleAndNoneAreDistinguished() {
        assertThat(CompanyNameMatcher.compare("Acme Technologies", "acme technologies inc")).isEqualTo(Confidence.EXACT);
        assertThat(CompanyNameMatcher.compare("Acme", "Acme Cloud Services")).isEqualTo(Confidence.POSSIBLE);
        assertThat(CompanyNameMatcher.compare("Acme Cloud Services", "Acme")).isEqualTo(Confidence.POSSIBLE);
        assertThat(CompanyNameMatcher.compare("Globex", "Acme")).isEqualTo(Confidence.NONE);
        // a shared word in the middle/end is not enough; nor are very short distinctive names
        assertThat(CompanyNameMatcher.compare("Global Logistics", "Acme Logistics")).isEqualTo(Confidence.NONE);
        assertThat(CompanyNameMatcher.compare("AB", "AB Cloud")).isEqualTo(Confidence.NONE);
        assertThat(CompanyNameMatcher.compare("Acme", "Acmeco")).isEqualTo(Confidence.NONE);
        assertThat(CompanyNameMatcher.compare("", "Acme")).isEqualTo(Confidence.NONE);
        assertThat(CompanyNameMatcher.compare(null, null)).isEqualTo(Confidence.NONE);
    }
}
