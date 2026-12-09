package com.careerpilot.analysis.dto;

import com.careerpilot.ai.schema.CareerReportExtractionResult;
import java.time.Instant;
import java.util.List;

/** Kaydedilmiş kariyer raporu. {@code snapshot}, raporun dayandığı deterministik veri özetidir (şeffaflık). */
public record CareerReportResponse(
        Long id, Instant generatedAt, String modelUsed, String promptVersion, boolean cached,
        CareerReportExtractionResult report, Snapshot snapshot, String disclaimer) {

    public record Snapshot(
            int skillCount, int totalJobs, int analyzedJobs, int submittedApplications, int rejectedApplications,
            int interviewApplications, int offerApplications, List<String> limitations) {
    }

    public record Summary(Long id, Instant generatedAt, String modelUsed, int analyzedJobs, int submittedApplications) {
    }

    public static final String DISCLAIMER =
            "This report is a data-based suggestion built only from your own profile, saved job postings and "
                    + "applications. It is not a prediction of hiring outcomes, and it never states why a company "
                    + "rejected you unless you recorded the company's own reason.";
}
