package com.careerpilot.calendar;

import com.careerpilot.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;

/**
 * Yalnızca KULLANICININ MANUEL EKLEDİĞİ etkinlikler bu tabloda tutulur (FR-13).
 * Başvuru son tarihleri, mülakatlar, network takip tarihleri ve öğrenme hedefleri
 * ayrı tablo/senkronizasyon gerektirmeden ilgili modüllerden query-time aggregation
 * ile okunur (bkz. docs/decisions — Calendar Aggregation Strategy).
 */
@Entity
@Table(name = "calendar_event")
public class CalendarEvent extends BaseEntity {

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "event_date", nullable = false)
    private LocalDate eventDate;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public LocalDate getEventDate() {
        return eventDate;
    }

    public void setEventDate(LocalDate eventDate) {
        this.eventDate = eventDate;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
