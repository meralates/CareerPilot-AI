package com.careerpilot.insights;

import com.careerpilot.insights.dto.InsightsFilter;
import com.careerpilot.insights.dto.InsightsResponse;
import com.careerpilot.insights.dto.InsightsResponse.AverageMetric;
import com.careerpilot.insights.dto.InsightsResponse.CountItem;
import com.careerpilot.insights.dto.InsightsResponse.FilterOptions;
import com.careerpilot.insights.dto.InsightsResponse.FunnelStage;
import com.careerpilot.insights.dto.InsightsResponse.Metrics;
import com.careerpilot.insights.dto.InsightsResponse.RateMetric;
import com.careerpilot.insights.dto.InsightsResponse.TimeBucket;
import com.careerpilot.job.ApplicationStatus;
import com.careerpilot.job.ResponseSource;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Application Insights'ın deterministik hesap çekirdeği (AI yok, veritabanı yok).
 *
 * <h3>Tanımlar</h3>
 * <ul>
 *   <li><b>Total</b>: filtrelenmiş, SAVED-olmayan başvurular. Yalnızca kaydedilmiş ilanlar sayılmaz.</li>
 *   <li><b>Active</b>: güncel durumu APPLIED, ASSESSMENT veya INTERVIEW olanlar (OFFER/REJECTED/WITHDRAWN sonuçlanmıştır).</li>
 *   <li><b>Response Rate</b> = en az bir {@code COMPANY_RESPONSE} kaydı olan başvuru / Total. Kullanıcının kendi
 *       durum güncellemeleri ve otomatik "başvurunuz alındı" bildirimleri geri dönüş SAYILMAZ.</li>
 *   <li><b>Interview Rate</b> = durum geçmişinde en az bir INTERVIEW kaydı olan başvuru / Total.</li>
 *   <li><b>Offer / Rejection Count</b>: geçmişinde en az bir OFFER / REJECTED kaydı olan başvuru sayısı.</li>
 *   <li><b>Average Response Time</b>: başvuru tarihi → ilk COMPANY_RESPONSE günü (gün), yeterli örnek varsa.</li>
 *   <li><b>Funnel</b>: Applied (Total) → Assessment → Interview → Offer; her aşama "geçmişte o duruma gelmiş"
 *       başvuru sayısıdır, aşamalar arası sıra varsayılmaz.</li>
 * </ul>
 * Payda/örnek 0 ise oran/ortalama {@code null} döner (sıfıra bölme yok). 1-2 örnekte gerçek değer pay/payda ve
 * {@code smallSample} bayrağıyla döner; arayüz "Small sample size" uyarısı gösterir.
 */
public final class InsightsCalculator {

    public static final int MIN_SAMPLE_SIZE = 3;
    private static final int WEEKLY_MAX_SPAN_DAYS = 120;
    private static final int TOP_ROLES = 10;
    private static final Set<ApplicationStatus> ACTIVE_STATUSES =
            EnumSet.of(ApplicationStatus.APPLIED, ApplicationStatus.ASSESSMENT, ApplicationStatus.INTERVIEW);

    private InsightsCalculator() {}

    public static InsightsResponse calculate(Collection<ApplicationFacts> all, InsightsFilter filter, ZoneId zone) {
        List<ApplicationFacts> submitted =
                all.stream().filter(a -> a.currentStatus() != ApplicationStatus.SAVED).toList();
        List<ApplicationFacts> apps = submitted.stream().filter(a -> matches(a, filter)).toList();

        int total = apps.size();
        int active = (int) apps.stream().filter(a -> ACTIVE_STATUSES.contains(a.currentStatus())).count();
        int responded = (int) apps.stream().filter(ApplicationFacts::hasCompanyResponse).count();
        int interviewed = (int) apps.stream().filter(a -> a.reached(ApplicationStatus.INTERVIEW)).count();
        int assessed = (int) apps.stream().filter(a -> a.reached(ApplicationStatus.ASSESSMENT)).count();
        int offers = (int) apps.stream().filter(a -> a.reached(ApplicationStatus.OFFER)).count();
        int rejections = (int) apps.stream().filter(a -> a.reached(ApplicationStatus.REJECTED)).count();

        Metrics metrics = new Metrics(
                total,
                active,
                rate(responded, total),
                rate(interviewed, total),
                offers,
                rejections,
                averageResponseTime(apps, zone));

        List<FunnelStage> funnel = List.of(
                stage("Applied", total, total),
                stage("Assessment", assessed, total),
                stage("Interview", interviewed, total),
                stage("Offer", offers, total));

        boolean weekly = spanDays(apps) <= WEEKLY_MAX_SPAN_DAYS;
        return new InsightsResponse(
                metrics,
                weekly ? "WEEK" : "MONTH",
                timeSeries(apps, weekly),
                counts(apps, a -> a.currentStatus().name(), Integer.MAX_VALUE),
                counts(apps, a -> a.source().name(), Integer.MAX_VALUE),
                counts(apps, a -> blankToNull(a.position()), TOP_ROLES),
                counts(apps, a -> blankToNull(a.seniority()), Integer.MAX_VALUE),
                funnel,
                new FilterOptions(distinctRoles(submitted)),
                MIN_SAMPLE_SIZE);
    }

    private static boolean matches(ApplicationFacts a, InsightsFilter f) {
        if (f.from() != null && a.effectiveDate().isBefore(f.from())) {
            return false;
        }
        if (f.to() != null && a.effectiveDate().isAfter(f.to())) {
            return false;
        }
        if (f.status() != null && a.currentStatus() != f.status()) {
            return false;
        }
        if (f.source() != null && a.source() != f.source()) {
            return false;
        }
        return f.targetRole() == null
                || f.targetRole().isBlank()
                || (a.position() != null && a.position().trim().equalsIgnoreCase(f.targetRole().trim()));
    }

    private static RateMetric rate(int numerator, int denominator) {
        Double percentage = denominator >= 1 ? round1(numerator * 100.0 / denominator) : null;
        return new RateMetric(numerator, denominator, percentage, isSmall(denominator), denominator >= MIN_SAMPLE_SIZE);
    }

    private static boolean isSmall(int sample) {
        return sample >= 1 && sample < MIN_SAMPLE_SIZE;
    }

    private static FunnelStage stage(String name, int count, int applied) {
        Double percent = applied >= 1 ? round1(count * 100.0 / applied) : null;
        return new FunnelStage(name, count, percent);
    }

    private static AverageMetric averageResponseTime(List<ApplicationFacts> apps, ZoneId zone) {
        List<Long> days = new ArrayList<>();
        for (ApplicationFacts app : apps) {
            Optional<LocalDate> firstResponse = app.events().stream()
                    .filter(e -> e.responseSource() == ResponseSource.COMPANY_RESPONSE)
                    .map(e -> e.at().atZone(zone).toLocalDate())
                    .min(Comparator.naturalOrder());
            Optional<LocalDate> start = Optional.ofNullable(app.appliedDate())
                    .or(() -> app.events().stream()
                            .filter(e -> e.status() == ApplicationStatus.APPLIED)
                            .findFirst()
                            .map(e -> e.at().atZone(zone).toLocalDate()));
            if (firstResponse.isPresent() && start.isPresent()) {
                long diff = ChronoUnit.DAYS.between(start.get(), firstResponse.get());
                if (diff >= 0) {
                    days.add(diff);
                }
            }
        }
        Double average = days.isEmpty()
                ? null
                : round1(days.stream().mapToLong(Long::longValue).average().orElse(0));
        return new AverageMetric(average, days.size(), isSmall(days.size()), days.size() >= MIN_SAMPLE_SIZE);
    }

    private static long spanDays(List<ApplicationFacts> apps) {
        if (apps.isEmpty()) {
            return 0;
        }
        LocalDate min = apps.stream().map(ApplicationFacts::effectiveDate).min(Comparator.naturalOrder()).get();
        LocalDate max = apps.stream().map(ApplicationFacts::effectiveDate).max(Comparator.naturalOrder()).get();
        return ChronoUnit.DAYS.between(min, max);
    }

    private static List<TimeBucket> timeSeries(List<ApplicationFacts> apps, boolean weekly) {
        if (apps.isEmpty()) {
            return List.of();
        }
        Function<LocalDate, LocalDate> bucketStart = weekly
                ? d -> d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                : d -> d.withDayOfMonth(1);
        Map<LocalDate, Integer> counts = new LinkedHashMap<>();
        LocalDate first = apps.stream().map(a -> bucketStart.apply(a.effectiveDate())).min(Comparator.naturalOrder()).get();
        LocalDate last = apps.stream().map(a -> bucketStart.apply(a.effectiveDate())).max(Comparator.naturalOrder()).get();
        for (LocalDate cursor = first; !cursor.isAfter(last); cursor = weekly ? cursor.plusWeeks(1) : cursor.plusMonths(1)) {
            counts.put(cursor, 0);
        }
        apps.forEach(a -> counts.merge(bucketStart.apply(a.effectiveDate()), 1, Integer::sum));
        return counts.entrySet().stream().map(e -> new TimeBucket(e.getKey(), e.getValue())).toList();
    }

    /** Büyük/küçük harf duyarsız gruplar; etiket ilk görülen yazımdır. Null/boş etiketler atlanır. */
    private static List<CountItem> counts(List<ApplicationFacts> apps, Function<ApplicationFacts, String> label, int limit) {
        Map<String, String> display = new LinkedHashMap<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (ApplicationFacts app : apps) {
            String value = label.apply(app);
            if (value == null) {
                continue;
            }
            String key = value.trim().toLowerCase(Locale.ROOT);
            display.putIfAbsent(key, value.trim());
            counts.merge(key, 1, Integer::sum);
        }
        return counts.entrySet().stream()
                .map(e -> new CountItem(display.get(e.getKey()), e.getValue()))
                .sorted(Comparator.comparingInt(CountItem::count).reversed().thenComparing(CountItem::label))
                .limit(limit)
                .toList();
    }

    private static List<String> distinctRoles(List<ApplicationFacts> submitted) {
        Map<String, String> display = new LinkedHashMap<>();
        for (ApplicationFacts app : submitted) {
            String role = blankToNull(app.position());
            if (role != null) {
                display.putIfAbsent(role.trim().toLowerCase(Locale.ROOT), role.trim());
            }
        }
        return display.values().stream().sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
