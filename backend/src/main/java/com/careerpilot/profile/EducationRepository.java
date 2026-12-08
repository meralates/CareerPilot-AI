package com.careerpilot.profile;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EducationRepository extends JpaRepository<Education, Long> {
    List<Education> findByUserProfileIdOrderByStartDateDesc(Long userProfileId);
}
