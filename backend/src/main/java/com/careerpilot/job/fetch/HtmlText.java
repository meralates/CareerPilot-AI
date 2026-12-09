package com.careerpilot.job.fetch;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.web.util.HtmlUtils;

/** Bağımlılıksız, kaba HTML → düz metin dönüşümü; varsa schema.org JobPosting (JSON-LD) önceliklidir. */
final class HtmlText {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Pattern LD_JSON = Pattern.compile(
            "<script[^>]*type=[\"']application/ld\\+json[\"'][^>]*>(.*?)</script>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
    private static final Pattern DROP_BLOCKS = Pattern.compile(
            "<(script|style|noscript|svg|head)[^>]*>.*?</\\1>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
    private static final Pattern BLOCK_TAGS = Pattern.compile(
            "</?(p|div|br|li|ul|ol|h[1-6]|tr|td|th|table|section|article|header|footer|nav|aside|dd|dt)[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern ANY_TAG = Pattern.compile("<[^>]+>");

    private HtmlText() {
    }

    static String extract(String html) {
        StringBuilder out = new StringBuilder();
        Matcher ld = LD_JSON.matcher(html);
        while (ld.find()) {
            appendJobPosting(out, ld.group(1));
        }
        String body = DROP_BLOCKS.matcher(html).replaceAll(" ");
        body = BLOCK_TAGS.matcher(body).replaceAll("\n");
        body = ANY_TAG.matcher(body).replaceAll("");
        body = HtmlUtils.htmlUnescape(body);
        out.append(normalize(body));
        return normalize(out.toString());
    }

    static String normalize(String text) {
        return text.replace(' ', ' ').replaceAll("[ \\t\\x0B\\f\\r]+", " ")
                .replaceAll(" ?\\n ?", "\n").replaceAll("\\n{3,}", "\n\n").trim();
    }

    private static void appendJobPosting(StringBuilder out, String json) {
        try {
            JsonNode root = MAPPER.readTree(json.trim());
            visit(out, root);
        } catch (Exception ignored) {
            // Bozuk JSON-LD sessizce atlanır; düz metin yolu devam eder.
        }
    }

    private static void visit(StringBuilder out, JsonNode node) {
        if (node == null) {
            return;
        }
        if (node.isArray()) {
            node.forEach(n -> visit(out, n));
            return;
        }
        if (node.has("@graph")) {
            visit(out, node.get("@graph"));
        }
        JsonNode type = node.get("@type");
        if (type != null && type.asText("").toLowerCase(Locale.ROOT).contains("jobposting")) {
            out.append("Job title: ").append(node.path("title").asText("")).append('\n');
            String org = node.path("hiringOrganization").path("name").asText("");
            if (!org.isBlank()) {
                out.append("Company: ").append(org).append('\n');
            }
            String location = node.path("jobLocation").path("address").path("addressLocality").asText("");
            if (!location.isBlank()) {
                out.append("Location: ").append(location).append('\n');
            }
            String description = node.path("description").asText("");
            if (!description.isBlank()) {
                String plain = HtmlUtils.htmlUnescape(description);
                out.append(ANY_TAG.matcher(BLOCK_TAGS.matcher(plain).replaceAll("\n")).replaceAll(" ")).append("\n\n");
            }
        }
    }
}
