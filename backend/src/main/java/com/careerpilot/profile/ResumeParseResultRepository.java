package com.careerpilot.profile;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResumeParseResultRepository extends JpaRepository<ResumeParseResult, Long> {

    Optional<ResumeParseResult> findByCacheKeyAndStatus(String cacheKey, ParseStatus status);

    List<ResumeParseResult> findByResumeIdOrderByCreatedAtDesc(Long resumeId);

    Optional<ResumeParseResult> findByIdAndResumeId(Long id, Long resumeId);
}
