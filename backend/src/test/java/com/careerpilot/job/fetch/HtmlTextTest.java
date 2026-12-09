package com.careerpilot.job.fetch;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class HtmlTextTest {

    @Test
    void stripsScriptsStylesAndTagsAndDecodesEntities() {
        String html = "<html><head><title>x</title><style>.a{}</style></head><body><script>alert('hi')</script>"
                + "<h1>Backend&nbsp;Engineer</h1><p>Build &amp; run services with <b>Java</b>.</p><ul><li>Spring</li><li>Docker</li></ul></body></html>";
        String text = HtmlText.extract(html);
        assertThat(text).contains("Backend Engineer").contains("Build & run services with Java.").contains("Spring").contains("Docker")
                .doesNotContain("alert").doesNotContain("<").doesNotContain(".a{}");
    }

    @Test
    void prefersSchemaOrgJobPostingJsonLdWhenPresent() {
        String html = "<html><body><script type=\"application/ld+json\">{\"@context\":\"https://schema.org\",\"@type\":\"JobPosting\","
                + "\"title\":\"Platform Engineer\",\"hiringOrganization\":{\"name\":\"Initech\"},"
                + "\"description\":\"&lt;p&gt;Must know Kubernetes&lt;/p&gt;\"}</script><div>Cookie banner</div></body></html>";
        String text = HtmlText.extract(html);
        assertThat(text).startsWith("Job title: Platform Engineer").contains("Company: Initech").contains("Must know Kubernetes");
    }

    @Test
    void malformedJsonLdIsIgnored() {
        assertThat(HtmlText.extract("<script type=\"application/ld+json\">{oops</script><p>Visible text</p>")).contains("Visible text");
    }
}
