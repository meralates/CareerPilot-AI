package com.careerpilot.roadmap;

import com.careerpilot.analysis.AnalysisStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoadmapRepository extends JpaRepository<Roadmap, Long> {

    Optional<Roadmap> findByCacheKeyAndStatus(String cacheKey, AnalysisStatus status);

    Optional<Roadmap> findFirstByUserProfileIdAndStatusOrderByCreatedAtDesc(Long userProfileId, AnalysisStatus status);

    /** Aktif plan: en son oluşturulan, yaşam döngüsü ACTIVE olan başarılı roadmap. */
    Optional<Roadmap> findFirstByUserProfileIdAndStatusAndLifecycleOrderByCreatedAtDesc(
            Long userProfileId, AnalysisStatus status, RoadmapLifecycle lifecycle);

    List<Roadmap> findByUserProfileIdAndStatusOrderByCreatedAtDesc(Long userProfileId, AnalysisStatus status);

    Optional<Roadmap> findByIdAndUserProfileIdAndStatus(Long id, Long userProfileId, AnalysisStatus status);
}
