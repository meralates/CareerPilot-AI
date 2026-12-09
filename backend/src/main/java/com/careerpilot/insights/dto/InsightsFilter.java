package com.careerpilot.insights.dto;

import com.careerpilot.job.ApplicationSource;
import com.careerpilot.job.ApplicationStatus;
import java.time.LocalDate;

/** Tüm alanlar isteğe bağlı; tarih aralığı etkin başvuru tarihine (bkz. ApplicationFacts) uygulanır. */
public record InsightsFilter(
        LocalDate from, LocalDate to, ApplicationStatus status, ApplicationSource source, String targetRole) {

    public static InsightsFilter none() {
        return new InsightsFilter(null, null, null, null, null);
    }
}
