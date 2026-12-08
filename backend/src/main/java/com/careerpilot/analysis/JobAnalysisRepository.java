package com.careerpilot.analysis;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JobAnalysisRepository extends JpaRepository<JobAnalysis, Long> {

    Optional<JobAnalysis> findByCacheKeyAndStatus(String cacheKey, AnalysisStatus status);

    List<JobAnalysis> findByJobPostingIdOrderByCreatedAtDesc(Long jobPostingId);

    Optional<JobAnalysis> findFirstByJobPostingIdAndStatusOrderByCreatedAtDesc(Long jobPostingId, AnalysisStatus status);
}
