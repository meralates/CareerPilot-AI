package com.careerpilot.job;

import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import java.util.Collection;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StatusEventRepository extends JpaRepository<StatusEvent, Long> {
    List<StatusEvent> findByApplicationIdOrderByEventAtAsc(Long applicationId);

    List<StatusEvent> findByApplicationIdIn(Collection<Long> applicationIds);

    /** Planlanan mülakatlar [from, to); ilan ve başvuru tek sorguda gelir. */
    @Query("""
            SELECT e FROM StatusEvent e JOIN FETCH e.application a JOIN FETCH a.jobPosting
            WHERE e.status = com.careerpilot.job.ApplicationStatus.INTERVIEW
              AND a.jobPosting.ownerId = :ownerId
              AND e.scheduledAt >= :from AND e.scheduledAt < :to
            ORDER BY e.scheduledAt ASC, e.id ASC
            """)
    List<StatusEvent> findInterviewsScheduledBetween(@Param("ownerId") Long ownerId, @Param("from") Instant from, @Param("to") Instant to);
}
