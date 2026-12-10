package com.careerpilot.analysis.opportunity;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OpportunityAnalysisRepository extends JpaRepository<OpportunityAnalysis, Long> {

    /** İlanın en son üretilen analiz sürümü. */
    Optional<OpportunityAnalysis> findFirstByJobPostingIdAndOwnerIdOrderByUpdatedAtDescIdDesc(Long jobPostingId, Long ownerId);

    /** Belirli bir uyumluluk analizine bağlı sürüm. */
    Optional<OpportunityAnalysis> findFirstByJobAnalysisIdAndOwnerIdOrderByIdDesc(Long jobAnalysisId, Long ownerId);
}
