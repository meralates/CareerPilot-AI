package com.careerpilot.job.dto;

import com.careerpilot.job.Application;
import com.careerpilot.job.ApplicationSource;
import com.careerpilot.job.ApplicationStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ApplicationResponse(
        Long id,
        Long jobPostingId,
        Long resumeId,
        Long referralContactId,
        ApplicationSource source,
        LocalDate appliedDate,
        ApplicationStatus status,
        String notes,
        Instant firstResponseAt,
        List<Instant> interviewDates,
        List<StatusEventResponse> statusHistory) {

    public static ApplicationResponse from(Application application, List<StatusEventResponse> statusHistory) {
        Instant firstResponseAt = statusHistory.stream()
                .filter(event -> event.status() == ApplicationStatus.ASSESSMENT
                        || event.status() == ApplicationStatus.INTERVIEW
                        || event.status() == ApplicationStatus.OFFER
                        || event.status() == ApplicationStatus.REJECTED)
                .map(StatusEventResponse::eventAt)
                .min(Instant::compareTo)
                .orElse(null);
        List<Instant> interviewDates = statusHistory.stream()
                .filter(event -> event.status() == ApplicationStatus.INTERVIEW)
                .map(StatusEventResponse::eventAt)
                .toList();
        return new ApplicationResponse(
                application.getId(),
                application.getJobPosting().getId(),
                application.getResume() != null ? application.getResume().getId() : null,
                application.getReferralContact() != null ? application.getReferralContact().getId() : null,
                application.getSource(),
                application.getAppliedDate(),
                application.getStatus(),
                application.getNotes(),
                firstResponseAt,
                interviewDates,
                statusHistory);
    }
}
