package com.careerpilot.insights;

import static org.assertj.core.api.Assertions.assertThat;

import com.careerpilot.insights.ApplicationFacts.Event;
import com.careerpilot.insights.dto.InsightsFilter;
import com.careerpilot.insights.dto.InsightsResponse;
import com.careerpilot.job.ApplicationSource;
import com.careerpilot.job.ApplicationStatus;
import com.careerpilot.job.ResponseSource;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Saf hesap testleri: veritabanı/AI yok, yalnızca kurgusal başvurular. */
class InsightsCalculatorTest {

    private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");
    private long nextId = 1;

    private static Instant at(String date) {
        return LocalDate.parse(date).atTime(12, 0).atZone(ISTANBUL).toInstant();
    }

    private static Event ev(ApplicationStatus status, String date, ResponseSource source) {
        return new Event(status, at(date), source);
    }

    private ApplicationFacts app(
            String position,
            ApplicationSource source,
            ApplicationStatus current,
            String applied,
            Event... events) {
        LocalDate appliedDate = applied == null ? null : LocalDate.parse(applied);
        return new ApplicationFacts(nextId++, position, null, source, current, appliedDate,
                appliedDate != null ? appliedDate : LocalDate.parse("2027-01-01"), List.of(events));
    }

    private static InsightsResponse calc(List<ApplicationFacts> apps, InsightsFilter filter) {
        return InsightsCalculator.calculate(apps, filter, ISTANBUL);
    }

    @Test
    void emptyDataProducesZerosWithoutDivisionErrors() {
        InsightsResponse r = calc(List.of(), InsightsFilter.none());

        assertThat(r.metrics().totalApplications()).isZero();
        assertThat(r.metrics().responseRate().percentage()).isNull();
        assertThat(r.metrics().responseRate().sufficientData()).isFalse();
        assertThat(r.metrics().interviewRate().percentage()).isNull();
        assertThat(r.metrics().averageResponseTime().days()).isNull();
        assertThat(r.metrics().averageResponseTime().sampleSize()).isZero();
        assertThat(r.applicationsOverTime()).isEmpty();
        assertThat(r.statusDistribution()).isEmpty();
        assertThat(r.funnel()).extracting(f -> f.count()).containsOnly(0);
        assertThat(r.funnel()).extracting(f -> f.percentOfApplied()).containsOnlyNulls();
    }

    @Test
    void savedApplicationsAreNeverCounted() {
        List<ApplicationFacts> apps = List.of(
                app("Dev", ApplicationSource.LINKEDIN, ApplicationStatus.SAVED, null),
                app("Dev", ApplicationSource.LINKEDIN, ApplicationStatus.SAVED, null),
                app("Dev", ApplicationSource.LINKEDIN, ApplicationStatus.APPLIED, "2027-01-02"));

        InsightsResponse r = calc(apps, InsightsFilter.none());

        assertThat(r.metrics().totalApplications()).isEqualTo(1);
        assertThat(r.statusDistribution()).extracting(c -> c.label()).containsExactly("APPLIED");
        assertThat(r.metrics().responseRate().denominator()).isEqualTo(1);
    }

    @Test
    void userStatusChangesAndAutoAcknowledgementsAreNotCompanyResponses() {
        List<ApplicationFacts> apps = new ArrayList<>();
        // 1) kullanıcı kendi güncellemesiyle REJECTED yapmış -> geri dönüş DEĞİL
        apps.add(app("Dev", ApplicationSource.LINKEDIN, ApplicationStatus.REJECTED, "2027-01-02",
                ev(ApplicationStatus.APPLIED, "2027-01-02", ResponseSource.USER_UPDATE),
                ev(ApplicationStatus.REJECTED, "2027-01-20", ResponseSource.USER_UPDATE)));
        // 2) otomatik "başvurunuz alındı" -> geri dönüş DEĞİL
        apps.add(app("Dev", ApplicationSource.LINKEDIN, ApplicationStatus.APPLIED, "2027-01-03",
                ev(ApplicationStatus.APPLIED, "2027-01-03", ResponseSource.AUTO_ACKNOWLEDGEMENT)));
        // 3) gerçek şirket geri dönüşü
        apps.add(app("Dev", ApplicationSource.LINKEDIN, ApplicationStatus.ASSESSMENT, "2027-01-04",
                ev(ApplicationStatus.APPLIED, "2027-01-04", ResponseSource.USER_UPDATE),
                ev(ApplicationStatus.ASSESSMENT, "2027-01-10", ResponseSource.COMPANY_RESPONSE)));
        // 4) hiç hareket yok
        apps.add(app("Dev", ApplicationSource.LINKEDIN, ApplicationStatus.APPLIED, "2027-01-05"));

        InsightsResponse r = calc(apps, InsightsFilter.none());

        assertThat(r.metrics().responseRate().numerator()).isEqualTo(1);
        assertThat(r.metrics().responseRate().denominator()).isEqualTo(4);
        assertThat(r.metrics().responseRate().percentage()).isEqualTo(25.0);
    }

    @Test
    void interviewRateAndFunnelUseStatusHistoryNotCurrentStatus() {
        List<ApplicationFacts> apps = List.of(
                // Şu an REJECTED ama geçmişte INTERVIEW'a ulaşmış -> funnel'da Interview sayılır.
                app("Dev", ApplicationSource.NETWORK, ApplicationStatus.REJECTED, "2027-01-02",
                        ev(ApplicationStatus.APPLIED, "2027-01-02", ResponseSource.USER_UPDATE),
                        ev(ApplicationStatus.INTERVIEW, "2027-01-12", ResponseSource.COMPANY_RESPONSE),
                        ev(ApplicationStatus.REJECTED, "2027-01-25", ResponseSource.COMPANY_RESPONSE)),
                // Şu an APPLIED, geçmişte hiçbir ilerleme yok -> aşamalara varsayım yapılmaz.
                app("Dev", ApplicationSource.NETWORK, ApplicationStatus.APPLIED, "2027-01-03"),
                // Şu an OFFER ama kayıtlı geçmişinde ASSESSMENT/INTERVIEW yok -> yalnızca Offer sayılır.
                app("Dev", ApplicationSource.NETWORK, ApplicationStatus.OFFER, "2027-01-04",
                        ev(ApplicationStatus.OFFER, "2027-02-01", ResponseSource.COMPANY_RESPONSE)));

        InsightsResponse r = calc(apps, InsightsFilter.none());

        assertThat(r.metrics().interviewRate().numerator()).isEqualTo(1);
        assertThat(r.metrics().interviewRate().denominator()).isEqualTo(3);
        assertThat(r.metrics().interviewRate().percentage()).isEqualTo(33.3);
        assertThat(r.metrics().offerCount()).isEqualTo(1);
        assertThat(r.metrics().rejectionCount()).isEqualTo(1);
        assertThat(r.metrics().activeApplications()).isEqualTo(1);
        assertThat(r.funnel()).extracting(f -> f.stage() + ":" + f.count())
                .containsExactly("Applied:3", "Assessment:0", "Interview:1", "Offer:1");
    }

    @Test
    void smallSamplesShowRealRatesFlaggedAsSmallAndZeroDenominatorShowsNothing() {
        List<ApplicationFacts> apps = List.of(
                app("Dev", ApplicationSource.OTHER, ApplicationStatus.INTERVIEW, "2027-01-02",
                        ev(ApplicationStatus.INTERVIEW, "2027-01-10", ResponseSource.COMPANY_RESPONSE)),
                app("Dev", ApplicationSource.OTHER, ApplicationStatus.APPLIED, "2027-01-03"));

        InsightsResponse r = calc(apps, InsightsFilter.none());

        assertThat(r.metrics().responseRate().numerator()).isEqualTo(1);
        assertThat(r.metrics().responseRate().denominator()).isEqualTo(2);
        assertThat(r.metrics().responseRate().percentage()).isEqualTo(50.0);
        assertThat(r.metrics().responseRate().smallSample()).isTrue();
        assertThat(r.metrics().responseRate().sufficientData()).isFalse();
        assertThat(r.metrics().interviewRate().percentage()).isEqualTo(50.0);

        InsightsResponse one = calc(apps.subList(1, 2), InsightsFilter.none());
        assertThat(one.metrics().responseRate().percentage()).isEqualTo(0.0);
        assertThat(one.metrics().responseRate().smallSample()).isTrue();

        InsightsResponse none = calc(List.of(), InsightsFilter.none());
        assertThat(none.metrics().responseRate().percentage()).isNull();
        assertThat(none.metrics().responseRate().smallSample()).isFalse();
    }

    @Test
    void averageResponseTimeShowsSampleCountAndUsesCompanyResponsesOnly() {
        List<ApplicationFacts> apps = new ArrayList<>();
        apps.add(responded("2027-01-01", "2027-01-05")); // 4 gün
        apps.add(responded("2027-01-02", "2027-01-08")); // 6 gün
        // Kullanıcı güncellemesi ortalamaya girmez.
        apps.add(app("Dev", ApplicationSource.OTHER, ApplicationStatus.REJECTED, "2027-01-03",
                ev(ApplicationStatus.REJECTED, "2027-01-30", ResponseSource.USER_UPDATE)));

        var small = calc(apps, InsightsFilter.none()).metrics().averageResponseTime();
        assertThat(small.sampleSize()).isEqualTo(2);
        assertThat(small.days()).isEqualTo(5.0);
        assertThat(small.smallSample()).isTrue();
        assertThat(small.sufficientData()).isFalse();

        apps.add(responded("2027-01-04", "2027-01-09")); // 5 gün
        var avg = calc(apps, InsightsFilter.none()).metrics().averageResponseTime();
        assertThat(avg.sufficientData()).isTrue();
        assertThat(avg.sampleSize()).isEqualTo(3);
        assertThat(avg.days()).isEqualTo(5.0);
    }

    private ApplicationFacts responded(String applied, String responseDate) {
        return app("Dev", ApplicationSource.CAREER_SITE, ApplicationStatus.ASSESSMENT, applied,
                ev(ApplicationStatus.ASSESSMENT, responseDate, ResponseSource.COMPANY_RESPONSE));
    }

    @Test
    void filtersApplyConsistentlyToMetricsAndCharts() {
        List<ApplicationFacts> apps = List.of(
                app("Backend Engineer", ApplicationSource.LINKEDIN, ApplicationStatus.APPLIED, "2027-01-10"),
                app("backend engineer", ApplicationSource.LINKEDIN, ApplicationStatus.INTERVIEW, "2027-02-10",
                        ev(ApplicationStatus.INTERVIEW, "2027-02-20", ResponseSource.COMPANY_RESPONSE)),
                app("Data Engineer", ApplicationSource.NETWORK, ApplicationStatus.APPLIED, "2027-02-15"),
                app("Data Engineer", ApplicationSource.LINKEDIN, ApplicationStatus.REJECTED, "2027-03-01",
                        ev(ApplicationStatus.REJECTED, "2027-03-10", ResponseSource.COMPANY_RESPONSE)));

        // Tarih aralığı (uçlar dahil)
        InsightsResponse byDate = calc(apps, new InsightsFilter(
                LocalDate.parse("2027-02-10"), LocalDate.parse("2027-02-15"), null, null, null));
        assertThat(byDate.metrics().totalApplications()).isEqualTo(2);
        assertThat(byDate.statusDistribution()).extracting(c -> c.count()).containsExactly(1, 1);

        // Kaynak
        InsightsResponse bySource = calc(apps, new InsightsFilter(null, null, null, ApplicationSource.NETWORK, null));
        assertThat(bySource.metrics().totalApplications()).isEqualTo(1);
        assertThat(bySource.sources()).extracting(c -> c.label()).containsExactly("NETWORK");

        // Hedef rol: büyük/küçük harf duyarsız ve gruplama tek etiket
        InsightsResponse byRole = calc(apps, new InsightsFilter(null, null, null, null, "BACKEND ENGINEER"));
        assertThat(byRole.metrics().totalApplications()).isEqualTo(2);
        assertThat(byRole.targetRoles()).hasSize(1);
        assertThat(byRole.targetRoles().get(0).count()).isEqualTo(2);

        // Durum
        InsightsResponse byStatus = calc(apps, new InsightsFilter(null, null, ApplicationStatus.REJECTED, null, null));
        assertThat(byStatus.metrics().totalApplications()).isEqualTo(1);
        assertThat(byStatus.metrics().rejectionCount()).isEqualTo(1);

        // Filtre seçenekleri filtreden bağımsız, tüm roller
        assertThat(byStatus.filterOptions().targetRoles()).containsExactly("Backend Engineer", "Data Engineer");
    }

    @Test
    void timeSeriesFillsGapsAndSwitchesToMonthlyForLongRanges() {
        List<ApplicationFacts> weekly = List.of(
                app("Dev", ApplicationSource.OTHER, ApplicationStatus.APPLIED, "2027-01-04"), // Pazartesi
                app("Dev", ApplicationSource.OTHER, ApplicationStatus.APPLIED, "2027-01-20")); // 3 hafta sonra
        InsightsResponse w = calc(weekly, InsightsFilter.none());
        assertThat(w.granularity()).isEqualTo("WEEK");
        assertThat(w.applicationsOverTime()).extracting(b -> b.count()).containsExactly(1, 0, 1);

        List<ApplicationFacts> monthly = List.of(
                app("Dev", ApplicationSource.OTHER, ApplicationStatus.APPLIED, "2026-10-30"),
                app("Dev", ApplicationSource.OTHER, ApplicationStatus.APPLIED, "2027-03-02"));
        InsightsResponse m = calc(monthly, InsightsFilter.none());
        assertThat(m.granularity()).isEqualTo("MONTH");
        // Yıl geçişi: Ekim, Kasım, Aralık, Ocak, Şubat, Mart
        assertThat(m.applicationsOverTime()).extracting(b -> b.start().toString())
                .containsExactly("2026-10-01", "2026-11-01", "2026-12-01", "2027-01-01", "2027-02-01", "2027-03-01");
    }

    @Test
    void seniorityIsEmptyWhenNoPostingHasIt() {
        InsightsResponse r = calc(
                List.of(app("Dev", ApplicationSource.OTHER, ApplicationStatus.APPLIED, "2027-01-02")),
                InsightsFilter.none());
        assertThat(r.seniority()).isEmpty();
    }
}
