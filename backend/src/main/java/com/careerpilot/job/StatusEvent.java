package com.careerpilot.job;

import com.careerpilot.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Bir başvurunun tarihli durum geçmişi. "İlk geri dönüş tarihi" ve "mülakat tarihi" gibi bilgiler
 * ayrı sütunlar olarak değil, bu geçmiş üzerinden (ör. ilk ASSESSMENT/INTERVIEW kaydı) türetilir —
 * tekil kaynak ilkesi: tarih bilgisi tekrarlanmaz.
 */
@Entity
@Table(name = "status_event")
public class StatusEvent extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private Application application;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ApplicationStatus status;

    @Column(name = "event_at", nullable = false)
    private Instant eventAt;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    public Application getApplication() {
        return application;
    }

    public void setApplication(Application application) {
        this.application = application;
    }

    public ApplicationStatus getStatus() {
        return status;
    }

    public void setStatus(ApplicationStatus status) {
        this.status = status;
    }

    public Instant getEventAt() {
        return eventAt;
    }

    public void setEventAt(Instant eventAt) {
        this.eventAt = eventAt;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
