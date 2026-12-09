package com.careerpilot.calendar;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CalendarEventRepository extends JpaRepository<CalendarEvent, Long> {

    @Query("""
            SELECT e FROM CalendarEvent e
            LEFT JOIN FETCH e.jobPosting LEFT JOIN FETCH e.contact
            WHERE e.ownerId = :ownerId AND e.eventDate BETWEEN :from AND :to
            ORDER BY e.eventDate ASC, e.eventTime ASC, e.id ASC
            """)
    List<CalendarEvent> findBetween(@Param("ownerId") Long ownerId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            SELECT e FROM CalendarEvent e
            LEFT JOIN FETCH e.jobPosting LEFT JOIN FETCH e.contact
            WHERE e.id = :id AND e.ownerId = :ownerId
            """)
    java.util.Optional<CalendarEvent> findDetailedById(@Param("id") Long id, @Param("ownerId") Long ownerId);
}
