package com.careerpilot.job;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationRepository extends JpaRepository<Application, Long> {
    List<Application> findByJobPostingIdOrderByCreatedAtDesc(Long jobPostingId);

    List<Application> findAllByOrderByCreatedAtDesc();

    Optional<Application> findByIdAndJobPostingId(Long id, Long jobPostingId);
}
