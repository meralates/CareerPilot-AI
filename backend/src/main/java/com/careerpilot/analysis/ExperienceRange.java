package com.careerpilot.analysis;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * İlandaki deneyim süresi ifadesinin alt ve üst sınırı. "0–3 years" → min 0 / max 3; "3+ years" ve "at least 3 years"
 * → min 3; "up to 3 years" → max 3. Üst sınır hiçbir zaman asgari şart sayılmaz. {@code min} null ise alt sınır yoktur.
 */
public record ExperienceRange(Integer min, Integer max) {

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final String UNIT = "(?:years?\\b|yrs?\\b|yıl|sene)";
    private static final Pattern RANGE = Pattern.compile("(?<!\\d)(\\d{1,2})\\s*(?:-|–|—|~|to\\b|and\\b|ile\\b|ila\\b)\\s*"
            + "(\\d{1,2})\\s*\\+?\\s*" + UNIT, FLAGS);
    private static final Pattern UP_TO = Pattern.compile("(?:up\\s+to|maximum(?:\\s+of)?|max\\.?|no\\s+more\\s+than|"
            + "less\\s+than|fewer\\s+than|under|en\\s+fazla|en\\s+çok|azami)\\s*(\\d{1,2})\\s*" + UNIT
            + "|(?<!\\d)(\\d{1,2})\\s*yıla\\s+kadar", FLAGS);
    private static final Pattern MINIMUM = Pattern.compile("(?<!\\d)(\\d{1,2})\\s*\\+?\\s*(?:or\\s+more\\s+)?" + UNIT, FLAGS);

    /** Asgari şart (yoksa 0). */
    public int minimum() {
        return min == null ? 0 : min;
    }

    /** Metindeki tüm süre ifadeleri; aralık ve üst sınır ifadeleri asgari şart olarak ikinci kez okunmaz. */
    static List<ExperienceRange> all(String text) {
        List<ExperienceRange> found = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return found;
        }
        StringBuilder rest = new StringBuilder(text);
        Matcher m = RANGE.matcher(text);
        while (m.find()) {
            int a = Integer.parseInt(m.group(1));
            int b = Integer.parseInt(m.group(2));
            found.add(new ExperienceRange(Math.min(a, b), Math.max(a, b)));
            blank(rest, m.start(), m.end());
        }
        m = UP_TO.matcher(rest.toString());
        while (m.find()) {
            found.add(new ExperienceRange(null, Integer.parseInt(m.group(1) != null ? m.group(1) : m.group(2))));
            blank(rest, m.start(), m.end());
        }
        m = MINIMUM.matcher(rest.toString());
        while (m.find()) {
            found.add(new ExperienceRange(Integer.parseInt(m.group(1)), null));
        }
        return found;
    }

    /** En katı ifade (en yüksek alt sınır); süre ifadesi yoksa null. */
    public static ExperienceRange parse(String text) {
        ExperienceRange strictest = null;
        for (ExperienceRange r : all(text)) {
            if (strictest == null || r.minimum() > strictest.minimum()) {
                strictest = r;
            }
        }
        return strictest;
    }

    /**
     * Bir gereksinimin süre sınırları. İlan alıntısı önceliklidir. AI aralığın yalnızca üst sayısını aktarmışsa
     * ("0–3 years" → "3 years") ilan metnindeki aralık kullanılır.
     */
    public static ExperienceRange of(String name, String description, String minimumLevel, String sourceEvidence, String jobText) {
        ExperienceRange range = null;
        for (String part : new String[] {sourceEvidence, description, minimumLevel, name}) {
            range = parse(part);
            if (range != null) {
                break;
            }
        }
        if (range == null || range.max() != null) {
            return range;
        }
        int stated = range.minimum();
        List<ExperienceRange> inPosting = all(jobText);
        boolean alsoStatedAsMinimum = inPosting.stream().anyMatch(r -> r.max() == null && r.minimum() == stated);
        return alsoStatedAsMinimum ? range
                : inPosting.stream().filter(r -> r.max() != null && r.max() == stated).findFirst().orElse(range);
    }

    private static void blank(StringBuilder sb, int from, int to) {
        for (int i = from; i < to; i++) {
            sb.setCharAt(i, ' ');
        }
    }
}
