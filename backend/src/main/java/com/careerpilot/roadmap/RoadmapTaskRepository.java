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

    /** Konu silinmeden önce görevlerini konusuz bırakır (kalıcılık bağlamıyla tutarlı kalsın diye açıkça). */
    @org.springframework.data.jpa.repository.Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE RoadmapTask t SET t.topicGroup = null WHERE t.topicGroup.id = :topicId")
    void detachTopic(@Param("topicId") Long topicId);

    @Query("SELECT t FROM RoadmapTask t WHERE t.id = :id AND t.roadmap.userProfile.id = :profileId")
    Optional<RoadmapTask> findOwned(@Param("id") Long id, @Param("profileId") Long profileId);

    /** AI yeniden üretiminde yalnızca bunlar değiştirilebilir: dokunulmamış, bekleyen, AI kaynaklı görevler. */
    @Query("""
            SELECT t FROM RoadmapTask t
            WHERE t.roadmap.id = :roadmapId AND t.origin = com.careerpilot.roadmap.RoadmapOrigin.AI
              AND t.userModified = false AND t.status = com.careerpilot.roadmap.RoadmapTaskStatus.PENDING
            """)
    List<RoadmapTask> findReplaceable(@Param("roadmapId") Long roadmapId);

    @Query("""
            SELECT t FROM RoadmapTask t
            WHERE t.roadmap.id = :roadmapId AND t.dueDate BETWEEN :from AND :to
            ORDER BY t.dueDate ASC, t.id ASC
            """)
    List<RoadmapTask> findDueBetween(
            @Param("roadmapId") Long roadmapId, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
