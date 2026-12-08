package com.careerpilot.profile;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkExperienceRepository extends JpaRepository<WorkExperience, Long> {
    List<WorkExperience> findByUserProfileIdOrderByStartDateDesc(Long userProfileId);
}
