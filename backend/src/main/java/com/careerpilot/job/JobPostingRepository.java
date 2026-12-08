package com.careerpilot.job;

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
}
