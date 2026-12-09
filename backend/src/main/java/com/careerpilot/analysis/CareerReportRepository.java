package com.careerpilot.analysis;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CareerReportRepository extends JpaRepository<CareerReport, Long> {

    List<CareerReport> findByOwnerIdOrderByGeneratedAtDescIdDesc(Long ownerId);

    Optional<CareerReport> findByIdAndOwnerId(Long id, Long ownerId);

    Optional<CareerReport> findFirstByOwnerIdAndCacheKeyOrderByGeneratedAtDesc(Long ownerId, String cacheKey);
}
