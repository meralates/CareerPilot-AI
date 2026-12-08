package com.careerpilot.roadmap;

import com.careerpilot.analysis.AnalysisStatus;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoadmapRepository extends JpaRepository<Roadmap, Long> {

    Optional<Roadmap> findByCacheKeyAndStatus(String cacheKey, AnalysisStatus status);

    Optional<Roadmap> findFirstByUserProfileIdAndStatusOrderByCreatedAtDesc(Long userProfileId, AnalysisStatus status);
}
