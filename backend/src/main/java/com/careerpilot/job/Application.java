package com.careerpilot.job;

import com.careerpilot.common.BaseEntity;
import com.careerpilot.network.Contact;
import com.careerpilot.profile.Resume;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;

/**
 * Bir ilana yapılan başvuru kaydı. {@code resume} alanı kullanılan CV sürümüne tek yönlü işaret eder;
 * Resume tarafında Application'a geri referans YOKTUR (gereksiz çift yönlü FK'den kaçınılır).
 * {@code status = SAVED} olan kayıtlar gerçek başvuru istatistiklerine dahil edilmez (bkz. insights modülü).
 */
@Entity
@Table(name = "application")
public class Application extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_posting_id", nullable = false)
    private JobPosting jobPosting;

    /** Status SAVED iken henüz seçilmemiş olabilir. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resume_id")
    private Resume resume;

    /** Bu başvuruda referans olan network kişisi (varsa). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "referral_contact_id")
    private Contact referralContact;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 20)
    private ApplicationSource source;

    /** status = SAVED iken null olabilir. */
    @Column(name = "applied_date")
    private LocalDate appliedDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ApplicationStatus status;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    /** Şirketin belirttiği ret gerekçesi (yalnızca status = REJECTED iken anlamlı; yanıtsızlık ret sayılmaz). */
    @Enumerated(EnumType.STRING)
    @Column(name = "rejection_reason", length = 30)
    private RejectionReason rejectionReason;

    @Column(name = "company_feedback", columnDefinition = "TEXT")
    private String companyFeedback;

    public RejectionReason getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(RejectionReason rejectionReason) { this.rejectionReason = rejectionReason; }
    public String getCompanyFeedback() { return companyFeedback; }
    public void setCompanyFeedback(String companyFeedback) { this.companyFeedback = companyFeedback; }

    public JobPosting getJobPosting() {
        return jobPosting;
    }

    public void setJobPosting(JobPosting jobPosting) {
        this.jobPosting = jobPosting;
    }

    public Resume getResume() {
        return resume;
    }

    public void setResume(Resume resume) {
        this.resume = resume;
    }

    public Contact getReferralContact() {
        return referralContact;
    }

    public void setReferralContact(Contact referralContact) {
        this.referralContact = referralContact;
    }

    public ApplicationSource getSource() {
        return source;
    }

    public void setSource(ApplicationSource source) {
        this.source = source;
    }

    public LocalDate getAppliedDate() {
        return appliedDate;
    }

    public void setAppliedDate(LocalDate appliedDate) {
        this.appliedDate = appliedDate;
    }

    public ApplicationStatus getStatus() {
        return status;
    }

    public void setStatus(ApplicationStatus status) {
        this.status = status;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
