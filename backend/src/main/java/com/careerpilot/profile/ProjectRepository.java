package com.careerpilot.profile;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectRepository extends JpaRepository<Project, Long> {
    List<Project> findByUserProfileIdOrderByNameAsc(Long userProfileId);

    Optional<Project> findByIdAndUserProfileId(Long id, Long userProfileId);

    List<Project> findByRelatedSkills_IdOrderByNameAsc(Long skillId);
}
