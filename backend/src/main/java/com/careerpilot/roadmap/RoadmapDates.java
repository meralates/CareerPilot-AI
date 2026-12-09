package com.careerpilot.roadmap;

import java.time.LocalDate;

/** Plan başlangıç tarihinden deterministik vade hesabı: ay m, hafta w → başlangıç + (m-1) ay + 7w-1 gün. */
final class RoadmapDates {

    private RoadmapDates() {
    }

    static LocalDate dueDate(LocalDate start, int monthIndex, Integer weekInMonth) {
        if (start == null || weekInMonth == null) {
            return null;
        }
        return start.plusMonths(monthIndex - 1L).plusDays(7L * weekInMonth - 1);
    }
}
