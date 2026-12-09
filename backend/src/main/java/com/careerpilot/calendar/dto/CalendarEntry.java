package com.careerpilot.calendar.dto;

import com.careerpilot.calendar.CalendarEventType;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Takvim akışındaki tek satır: otomatik (kaynak modülden türetilmiş) veya manuel.
 * {@code id} kaynak-önekli ve kararlıdır (ör. {@code deadline-12}); aynı kaynak kayıt iki kez üretilmez.
 */
public record CalendarEntry(
        String id,
        Source source,
        CalendarEventType type,
        String title,
        LocalDate date,
        LocalTime time,
        String description,
        /** Yalnızca anlamlı olduğunda dolu: başvurulmuş ilan, tamamlanmış takip/öğrenme hedefi. */
        Boolean completed,
        Link link,
        /** Yalnızca MANUAL için: düzenleme/silme uç noktasında kullanılacak kimlik. */
        Long manualEventId) {

    public enum Source {
        AUTOMATIC,
        MANUAL
    }

    public enum LinkType {
        JOB,
        CONTACT,
        LEARNING
    }

    public record Link(LinkType type, Long id, String label) {}
}
