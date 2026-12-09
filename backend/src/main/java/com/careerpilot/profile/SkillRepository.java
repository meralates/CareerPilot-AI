package com.careerpilot.profile;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SkillRepository extends JpaRepository<Skill, Long> {

    List<Skill> findByUserProfileIdOrderByNameAsc(Long userProfileId);

    Optional<Skill> findByIdAndUserProfileId(Long id, Long userProfileId);

    @Query("""
            SELECT s FROM Skill s
            WHERE s.userProfile.id = :userProfileId
              AND (:category IS NULL OR s.category = :category)
              AND (:currentLevel IS NULL OR s.currentLevel = :currentLevel)
              AND (:learningStatus IS NULL OR s.learningStatus = :learningStatus)
            ORDER BY s.name ASC
            """)
    List<Skill> search(
            @Param("userProfileId") Long userProfileId,
            @Param("category") String category,
            @Param("currentLevel") Short currentLevel,
            @Param("learningStatus") LearningStatus learningStatus);

    List<Skill> findByUserProfileIdAndLearningGoalActiveTrueAndTargetDateBetweenOrderByTargetDateAscIdAsc(
            Long userProfileId, LocalDate from, LocalDate to);

    /** Yalnızca kullanıcının oluşturduğu VE şu an üzerinde çalıştığı (IN_PROGRESS) öğrenme hedefleri. */
    List<Skill> findByUserProfileIdAndLearningGoalActiveTrueAndLearningStatusOrderByTargetDateAscNameAsc(
            Long userProfileId, LearningStatus status);
}
