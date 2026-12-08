package com.careerpilot.roadmap;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoadmapTaskRepository extends JpaRepository<RoadmapTask, Long> {

    List<RoadmapTask> findByRoadmapIdOrderByMonthIndexAscIdAsc(Long roadmapId);

    Optional<RoadmapTask> findByIdAndRoadmapId(Long id, Long roadmapId);

    void deleteByRoadmapId(Long roadmapId);
}
