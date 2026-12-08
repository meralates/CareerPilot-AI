package com.careerpilot.analysis;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PreparationRepository extends JpaRepository<Preparation, Long> {

    Optional<Preparation> findByCacheKeyAndStatus(String cacheKey, AnalysisStatus status);

    List<Preparation> findByJobPostingIdAndTypeOrderByCreatedAtDesc(Long jobPostingId, PreparationType type);

    Optional<Preparation> findFirstByJobPostingIdAndResumeIdAndTypeAndStatusOrderByCreatedAtDesc(
            Long jobPostingId, Long resumeId, PreparationType type, AnalysisStatus status);

    Optional<Preparation> findFirstByJobPostingIdAndTypeAndStatusOrderByCreatedAtDesc(
            Long jobPostingId, PreparationType type, AnalysisStatus status);
}
