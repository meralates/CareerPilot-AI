package com.careerpilot.roadmap;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoadmapTopicRepository extends JpaRepository<RoadmapTopic, Long> {

    List<RoadmapTopic> findByRoadmapIdOrderByMonthIndexAscIdAsc(Long roadmapId);

    @Query("SELECT t FROM RoadmapTopic t WHERE t.id = :id AND t.roadmap.userProfile.id = :profileId")
    Optional<RoadmapTopic> findOwned(@Param("id") Long id, @Param("profileId") Long profileId);

    @Query("SELECT COUNT(k) FROM RoadmapTask k WHERE k.topicGroup.id = :topicId")
    long countTasks(@Param("topicId") Long topicId);

    List<RoadmapTopic> findByRoadmapIdAndOrigin(Long roadmapId, RoadmapOrigin origin);
}
