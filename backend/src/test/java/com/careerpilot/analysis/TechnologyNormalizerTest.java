package com.careerpilot.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** {@link TechnologyNormalizer}'ın deterministik normalleştirme kuralını (FR-06) doğrular —
 * Spring context'i gerektirmez, saf fonksiyon testi. */
class TechnologyNormalizerTest {

    @Test
    void caseAndWhitespaceVariantsNormalizeToTheSameKey() {
        assertThat(TechnologyNormalizer.normalize("Spring Boot"))
                .isEqualTo(TechnologyNormalizer.normalize("spring  boot"))
                .isEqualTo(TechnologyNormalizer.normalize("SPRING BOOT"))
                .isEqualTo(TechnologyNormalizer.normalize("  Spring Boot  "));
    }

    @Test
    void distinctTechnologiesNormalizeToDifferentKeys() {
        assertThat(TechnologyNormalizer.normalize("PostgreSQL"))
                .isNotEqualTo(TechnologyNormalizer.normalize("Postgres"));
    }

    @Test
    void nullNormalizesToEmptyString() {
        assertThat(TechnologyNormalizer.normalize(null)).isEmpty();
    }
}
