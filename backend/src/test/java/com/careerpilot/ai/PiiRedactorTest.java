package com.careerpilot.ai;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PiiRedactorTest {

    @Test
    void redactsEmailAddresses() {
        String redacted = PiiRedactor.redact("Contact me at john.doe@example.com for details.");
        assertThat(redacted).doesNotContain("john.doe@example.com").contains("[REDACTED_EMAIL]");
    }

    @Test
    void redactsPhoneNumbers() {
        String redacted = PiiRedactor.redact("Call +90 532 123 45 67 anytime.");
        assertThat(redacted).doesNotContain("532 123 45 67").contains("[REDACTED_PHONE]");
    }

    @Test
    void leavesUnrelatedTextUntouched() {
        String text = "5 years of backend experience with Spring Boot and PostgreSQL.";
        assertThat(PiiRedactor.redact(text)).isEqualTo(text);
    }

    @Test
    void handlesNullGracefully() {
        assertThat(PiiRedactor.redact(null)).isNull();
    }
}
