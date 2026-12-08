package com.careerpilot.job;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StatusEventRepository extends JpaRepository<StatusEvent, Long> {
    List<StatusEvent> findByApplicationIdOrderByEventAtAsc(Long applicationId);
}
