package com.careerpilot.roadmap;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoadmapSkillTargetRepository extends JpaRepository<RoadmapSkillTarget, Long> {

    List<RoadmapSkillTarget> findByRoadmapIdOrderByIdAsc(Long roadmapId);

    Optional<RoadmapSkillTarget> findByIdAndRoadmapId(Long id, Long roadmapId);
}
