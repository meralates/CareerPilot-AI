package com.careerpilot.calendar;

import com.careerpilot.common.BaseEntity;
import com.careerpilot.job.JobPosting;
import com.careerpilot.network.Contact;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Yalnızca KULLANICININ MANUEL EKLEDİĞİ etkinlikler bu tabloda tutulur (FR-13).
 * Başvuru son tarihleri, mülakatlar, network takip tarihleri ve öğrenme hedefleri
 * ayrı tablo/senkronizasyon gerektirmeden ilgili modüllerden query-time aggregation
 * ile okunur (bkz. docs/decisions — Calendar Aggregation Strategy).
 */
@Entity
@Table(name = "calendar_event")
public class CalendarEvent extends BaseEntity {

    /** Sahip kullanıcı (ADR-0006); servis katmanı her sorguda bu alana göre filtreler. */
    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;

    public Long getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(Long ownerId) {
        this.ownerId = ownerId;
    }

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 30)
    private CalendarEventType eventType = CalendarEventType.PERSONAL;

    /** Saat dilimi olmayan takvim günü (gün kayması olmaması için LocalDate). */
    @Column(name = "event_date", nullable = false)
    private LocalDate eventDate;

    /** İsteğe bağlı duvar saati (Europe/Istanbul); null = tüm gün. */
    @Column(name = "event_time")
    private LocalTime eventTime;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_posting_id")
    private JobPosting jobPosting;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contact_id")
    private Contact contact;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public CalendarEventType getEventType() {
        return eventType;
    }

    public void setEventType(CalendarEventType eventType) {
        this.eventType = eventType;
    }

    public LocalDate getEventDate() {
        return eventDate;
    }

    public void setEventDate(LocalDate eventDate) {
        this.eventDate = eventDate;
    }

    public LocalTime getEventTime() {
        return eventTime;
    }

    public void setEventTime(LocalTime eventTime) {
        this.eventTime = eventTime;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public JobPosting getJobPosting() {
        return jobPosting;
    }

    public void setJobPosting(JobPosting jobPosting) {
        this.jobPosting = jobPosting;
    }

    public Contact getContact() {
        return contact;
    }

    public void setContact(Contact contact) {
        this.contact = contact;
    }
}
