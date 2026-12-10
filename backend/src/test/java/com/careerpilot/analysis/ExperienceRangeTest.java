package com.careerpilot.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ExperienceRangeTest {

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
        "0–3 years of experience,0,3",
        "0-3 years,0,3",
        "1 to 3 years,1,3",
        "between 1 and 3 years of experience,1,3",
        "3+ years,3,-",
        "At least 3 years,3,-",
        "Up to 3 years of experience,-,3",
        "0-3 yıl deneyim,0,3",
        "En az 3 yıl deneyim,3,-",
        "En fazla 3 yıl,-,3",
    })
    void readsBothBoundsWithoutMixingThem(String text, Integer min, Integer max) {
        ExperienceRange range = ExperienceRange.parse(text);
        assertThat(range.min()).isEqualTo(min);
        assertThat(range.max()).isEqualTo(max);
    }

    @Test
    void anUpperNumberCopiedFromARangeIsNotTreatedAsAMinimum() {
        ExperienceRange range = ExperienceRange.of("3 years experience", "d", null, "3 years",
                "We welcome candidates with 0-3 years of experience.");
        assertThat(range.minimum()).isZero();
        assertThat(range.max()).isEqualTo(3);
    }

    @Test
    void internshipsCountOnlyWhenThePostingSaysSo() {
        assertThat(ExperienceFacts.internshipsAccepted("1+ years of experience, including internships.")).isTrue();
        assertThat(ExperienceFacts.internshipsAccepted("Staj deneyimi dahil 1 yıl.")).isTrue();
        assertThat(ExperienceFacts.internshipsAccepted("1+ years. Internships are not counted.")).isFalse();
        assertThat(ExperienceFacts.internshipsAccepted("We also run an internship program.")).isFalse();
    }
}
