package com.careerpilot.profile;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResumeRepository extends JpaRepository<Resume, Long> {
    List<Resume> findByUserProfileIdOrderByCreatedAtDesc(Long userProfileId);

    Optional<Resume> findByIdAndUserProfileId(Long id, Long userProfileId);

    List<Resume> findByUserProfileIdAndTypeOrderByVersionDesc(Long userProfileId, ResumeType type);
}
