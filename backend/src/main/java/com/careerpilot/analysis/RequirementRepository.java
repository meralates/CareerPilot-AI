package com.careerpilot.analysis;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RequirementRepository extends JpaRepository<Requirement, Long> {

    List<Requirement> findByJobAnalysisIdOrderByIdAsc(Long jobAnalysisId);

    void deleteByJobAnalysisId(Long jobAnalysisId);
}
