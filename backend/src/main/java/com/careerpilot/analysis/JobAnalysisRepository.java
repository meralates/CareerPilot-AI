package com.careerpilot.analysis;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JobAnalysisRepository extends JpaRepository<JobAnalysis, Long> {

    Optional<JobAnalysis> findByCacheKeyAndStatus(String cacheKey, AnalysisStatus status);

    List<JobAnalysis> findByJobPostingIdOrderByCreatedAtDesc(Long jobPostingId);

    Optional<JobAnalysis> findFirstByJobPostingIdAndStatusOrderByCreatedAtDesc(Long jobPostingId, AnalysisStatus status);

    /** Dashboard "recent analyses": ilan tek sorguda gelir. */
    @org.springframework.data.jpa.repository.Query("""
            SELECT a FROM JobAnalysis a JOIN FETCH a.jobPosting
            WHERE a.status = :status AND a.jobPosting.ownerId = :ownerId
            ORDER BY a.createdAt DESC, a.id DESC
            """)
    List<JobAnalysis> findRecentWithJob(
            @org.springframework.data.repository.query.Param("ownerId") Long ownerId,
            @org.springframework.data.repository.query.Param("status") AnalysisStatus status,
            org.springframework.data.domain.Pageable pageable);
}
