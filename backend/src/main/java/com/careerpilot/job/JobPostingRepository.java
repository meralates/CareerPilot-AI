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
            WHERE j.ownerId = :ownerId AND j.draft = false
              AND (:search IS NULL
                   OR LOWER(j.company) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%'))
                   OR LOWER(j.position) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')))
              AND (:seniority IS NULL OR j.seniority = :seniority)
              AND (:workMode IS NULL OR j.workMode = :workMode)
            ORDER BY j.createdAt DESC
            """)
    Page<JobPosting> search(
            @Param("ownerId") Long ownerId,
            @Param("search") String search,
            @Param("seniority") String seniority,
            @Param("workMode") WorkMode workMode,
            Pageable pageable);

    java.util.Optional<JobPosting> findByIdAndOwnerId(Long id, Long ownerId);

    /** Draft dahil tüm ilanlar (Career Intelligence: kayıtlı olmasa da analiz edilen ilanlar sayılır). */
    List<JobPosting> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    List<JobPosting> findByOwnerIdAndContentHash(Long ownerId, String contentHash);

    List<JobPosting> findByOwnerIdAndUrl(Long ownerId, String url);

    List<JobPosting> findByIdInAndOwnerId(java.util.Collection<Long> ids, Long ownerId);

    List<JobPosting> findByOwnerIdAndDraftFalseAndDeadlineBetweenOrderByDeadlineAscIdAsc(Long ownerId, LocalDate from, LocalDate to);

    /** Son başvuru tarihi geçmemiş ve henüz gerçekten başvurulmamış (SAVED dışı başvurusu olmayan) ilanlar. */
    @Query("""
            SELECT j FROM JobPosting j
            WHERE j.ownerId = :ownerId AND j.draft = false AND j.deadline >= :today
              AND NOT EXISTS (SELECT 1 FROM Application a
                              WHERE a.jobPosting = j AND a.status <> com.careerpilot.job.ApplicationStatus.SAVED)
            ORDER BY j.deadline ASC, j.id ASC
            """)
    List<JobPosting> findOpenDeadlinesFrom(@Param("ownerId") Long ownerId, @Param("today") LocalDate today, Pageable pageable);
}
