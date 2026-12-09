package com.careerpilot.job;

import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Pageable;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationRepository extends JpaRepository<Application, Long> {
    List<Application> findByJobPostingIdOrderByCreatedAtDesc(Long jobPostingId);

    List<Application> findAllByOrderByCreatedAtDesc();

    Optional<Application> findByIdAndJobPostingId(Long id, Long jobPostingId);

    /** Gerçek başvurular: SAVED (henüz başvurulmamış) kayıtlar hariç; ilan tek sorguda gelir (N+1 yok). */
    @Query("SELECT a FROM Application a JOIN FETCH a.jobPosting WHERE a.status <> com.careerpilot.job.ApplicationStatus.SAVED")
    List<Application> findAllSubmitted();

    @Query("""
            SELECT a FROM Application a JOIN FETCH a.jobPosting
            WHERE a.status <> com.careerpilot.job.ApplicationStatus.SAVED
            ORDER BY a.createdAt DESC, a.id DESC
            """)
    List<Application> findRecentSubmitted(Pageable pageable);

    @Query("""
            SELECT DISTINCT a.jobPosting.id FROM Application a
            WHERE a.jobPosting.id IN :jobIds AND a.status <> com.careerpilot.job.ApplicationStatus.SAVED
            """)
    List<Long> findSubmittedJobPostingIds(@Param("jobIds") Collection<Long> jobIds);

    long countByStatusNot(ApplicationStatus status);

    long countByStatusIn(Collection<ApplicationStatus> statuses);
}
