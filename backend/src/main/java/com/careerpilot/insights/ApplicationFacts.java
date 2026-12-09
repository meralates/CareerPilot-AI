package com.careerpilot.insights;

import com.careerpilot.job.Application;
import com.careerpilot.job.ApplicationSource;
import com.careerpilot.job.ApplicationStatus;
import com.careerpilot.job.ResponseSource;
import com.careerpilot.job.StatusEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;

/**
 * Insights hesabının veritabanından bağımsız girdisi (saf veri → kolay test). Hesap yalnızca
 * durum GEÇMİŞİNDEN yapılır; güncel durumdan geçmiş aşamalar hakkında varsayım üretilmez.
 */
public record ApplicationFacts(
        Long id,
        String position,
        String seniority,
        ApplicationSource source,
        ApplicationStatus currentStatus,
        LocalDate appliedDate,
        LocalDate effectiveDate,
        List<Event> events) {

    public record Event(ApplicationStatus status, Instant at, ResponseSource responseSource) {}

    /**
     * Etkin başvuru tarihi: kullanıcının girdiği başvuru tarihi, yoksa ilk APPLIED kaydının günü,
     * yoksa ilk SAVED-dışı kaydın günü, o da yoksa oluşturulma günü (Europe/Istanbul gün sınırı).
     */
    public static ApplicationFacts from(Application application, List<StatusEvent> statusEvents, ZoneId zone) {
        List<Event> events = statusEvents.stream()
                .map(e -> new Event(e.getStatus(), e.getEventAt(), e.getResponseSource()))
                .sorted(Comparator.comparing(Event::at))
                .toList();
        LocalDate effective = application.getAppliedDate();
        if (effective == null) {
            effective = events.stream()
                    .filter(e -> e.status() == ApplicationStatus.APPLIED)
                    .findFirst()
                    .or(() -> events.stream().filter(e -> e.status() != ApplicationStatus.SAVED).findFirst())
                    .map(e -> e.at().atZone(zone).toLocalDate())
                    .orElseGet(() -> application.getCreatedAt().atZone(zone).toLocalDate());
        }
        return new ApplicationFacts(
                application.getId(),
                application.getJobPosting().getPosition(),
                application.getJobPosting().getSeniority(),
                application.getSource(),
                application.getStatus(),
                application.getAppliedDate(),
                effective,
                events);
    }

    boolean reached(ApplicationStatus status) {
        return events.stream().anyMatch(e -> e.status() == status);
    }

    boolean hasCompanyResponse() {
        return events.stream().anyMatch(e -> e.responseSource() == ResponseSource.COMPANY_RESPONSE);
    }
}
