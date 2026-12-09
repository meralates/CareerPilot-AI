package com.careerpilot.roadmap;

import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoadmapTaskRepository extends JpaRepository<RoadmapTask, Long> {

    List<RoadmapTask> findByRoadmapIdOrderByMonthIndexAscIdAsc(Long roadmapId);

    Optional<RoadmapTask> findByIdAndRoadmapId(Long id, Long roadmapId);

    void deleteByRoadmapId(Long roadmapId);

    @Query("""
            SELECT t FROM RoadmapTask t
            WHERE t.roadmap.id = :roadmapId AND t.dueDate BETWEEN :from AND :to
            ORDER BY t.dueDate ASC, t.id ASC
            """)
    List<RoadmapTask> findDueBetween(
            @Param("roadmapId") Long roadmapId, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
