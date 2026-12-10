package com.careerpilot.analysis;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Kullanıcının kayıtlı çalışma dönemleri. Staj varsayılan olarak profesyonel deneyimden sayılmaz; yalnızca ilan açıkça
 * staj deneyimini kabul ediyorsa eklenir. Çakışan dönemler bir kez sayılır.
 */
public final class ExperienceFacts {

    public record Span(LocalDate start, LocalDate end, boolean internship, String text) {
    }

    private static final Pattern INTERNSHIP_ACCEPTED = Pattern.compile(
            "(?:includ\\w*|incl\\.)\\s+(?:relevant\\s+|any\\s+)?internships?"
                    + "|internships?(?:\\s+experience)?[^.\\n]{0,30}\\b(?:counts?|accepted|considered|included|qualif\\w+|welcome\\s+as\\s+experience)\\b"
                    + "|(?:professional|work)\\s+or\\s+internship\\s+experience|internship\\s+or\\s+(?:professional|work)\\s+experience"
                    + "|staj(?:\\s+deneyimi)?[^.\\n]{0,30}(?:dahil|sayıl\\w+|kabul)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern NEGATION = Pattern.compile(
            "\\bnot\\b|n't|exclud|sayılma|değil|hariç", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private final List<Span> spans;
    private final Double fixedYears;

    private ExperienceFacts(List<Span> spans, Double fixedYears) {
        this.spans = spans;
        this.fixedYears = fixedYears;
    }

    public static ExperienceFacts of(List<Span> spans) {
        return new ExperienceFacts(List.copyOf(spans), null);
    }

    /** Yalnızca toplam süre biliniyorsa (testler). */
    static ExperienceFacts ofYears(Double years) {
        return new ExperienceFacts(List.of(), years);
    }

    public static boolean internshipsAccepted(String jobText) {
        if (jobText == null) {
            return false;
        }
        for (String sentence : jobText.split("[\\n.;]")) {
            if (INTERNSHIP_ACCEPTED.matcher(sentence).find() && !NEGATION.matcher(sentence).find()) {
                return true;
            }
        }
        return false;
    }

    /** Çalışma kayıtlarının unvan + açıklama metni. */
    public String describeWork(boolean includeInternships) {
        return spans.stream().filter(s -> includeInternships || !s.internship())
                .map(s -> (s.internship() ? "internship " : "") + s.text())
                .collect(java.util.stream.Collectors.joining(" "));
    }

    public Double years(boolean includeInternships) {
        return fixedYears != null ? fixedYears : total(spans.stream().filter(s -> includeInternships || !s.internship()).toList());
    }

    /** Verilen teknolojilerden birini anan çalışma kayıtlarındaki süre; bilinemiyorsa null. */
    Double yearsMentioning(List<TechnologyCatalog.Entry> entries, boolean includeInternships) {
        if (fixedYears != null) {
            return null;
        }
        return total(spans.stream().filter(s -> includeInternships || !s.internship())
                .filter(s -> entries.stream().anyMatch(e -> e.matches(s.text()))).toList());
    }

    private static double total(List<Span> selected) {
        List<Span> sorted = new ArrayList<>(selected);
        sorted.sort(Comparator.comparing(Span::start));
        long days = 0;
        LocalDate curStart = null;
        LocalDate curEnd = null;
        for (Span span : sorted) {
            if (curEnd == null || span.start().isAfter(curEnd)) {
                if (curEnd != null) {
                    days += ChronoUnit.DAYS.between(curStart, curEnd);
                }
                curStart = span.start();
                curEnd = span.end();
            } else if (span.end().isAfter(curEnd)) {
                curEnd = span.end();
            }
        }
        if (curEnd != null) {
            days += ChronoUnit.DAYS.between(curStart, curEnd);
        }
        return Math.round(days / 365.25 * 10) / 10.0;
    }
}
