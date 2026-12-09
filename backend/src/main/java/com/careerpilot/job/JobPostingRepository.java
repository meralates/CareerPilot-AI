package com.careerpilot.job;

import java.util.List;
import java.time.LocalDate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JobPostingRepository extends JpaRepository<JobPosting, Long> {

    @Query("""
            SELECT j FROM JobPosting j
            WHERE (:search IS NULL
                   OR LOWER(j.company) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%'))
                   OR LOWER(j.position) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')))
              AND (:seniority IS NULL OR j.seniority = :seniority)
              AND (:workMode IS NULL OR j.workMode = :workMode)
            ORDER BY j.createdAt DESC
            """)
    Page<JobPosting> search(
            @Param("search") String search,
            @Param("seniority") String seniority,
            @Param("workMode") WorkMode workMode,
            Pageable pageable);

    List<JobPosting> findByDeadlineBetweenOrderByDeadlineAscIdAsc(LocalDate from, LocalDate to);

    /** Son başvuru tarihi geçmemiş ve henüz gerçekten başvurulmamış (SAVED dışı başvurusu olmayan) ilanlar. */
    @Query("""
            SELECT j FROM JobPosting j
            WHERE j.deadline >= :today
              AND NOT EXISTS (SELECT 1 FROM Application a
                              WHERE a.jobPosting = j AND a.status <> com.careerpilot.job.ApplicationStatus.SAVED)
            ORDER BY j.deadline ASC, j.id ASC
            """)
    List<JobPosting> findOpenDeadlinesFrom(@Param("today") LocalDate today, Pageable pageable);
}
