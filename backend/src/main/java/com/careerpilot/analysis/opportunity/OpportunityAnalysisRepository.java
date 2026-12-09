package com.careerpilot.analysis.opportunity;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OpportunityAnalysisRepository extends JpaRepository<OpportunityAnalysis, Long> {

    Optional<OpportunityAnalysis> findByJobPostingIdAndOwnerId(Long jobPostingId, Long ownerId);
}
