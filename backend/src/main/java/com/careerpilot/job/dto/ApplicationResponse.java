package com.careerpilot.job.dto;

import com.careerpilot.job.Application;
import com.careerpilot.job.ApplicationSource;
import com.careerpilot.job.ApplicationStatus;
import com.careerpilot.job.ResponseSource;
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
        List<StatusEventResponse> statusHistory,
        com.careerpilot.job.RejectionReason rejectionReason,
        String companyFeedback,
        String company,
        String position) {

    public static ApplicationResponse from(Application application, List<StatusEventResponse> statusHistory) {
        Instant firstResponseAt = statusHistory.stream()
                .filter(event -> event.responseSource() == ResponseSource.COMPANY_RESPONSE)
                .map(StatusEventResponse::eventAt)
                .min(Instant::compareTo)
                .orElse(null);
        List<Instant> interviewDates = statusHistory.stream()
                .filter(event -> event.status() == ApplicationStatus.INTERVIEW && event.scheduledAt() != null)
                .map(StatusEventResponse::scheduledAt)
                .sorted()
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
                statusHistory,
                application.getRejectionReason(),
                application.getCompanyFeedback(),
                application.getJobPosting().getCompany(),
                application.getJobPosting().getPosition());
    }
}
