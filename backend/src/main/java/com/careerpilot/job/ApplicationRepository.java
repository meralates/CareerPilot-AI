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

    @Query("SELECT a FROM Application a WHERE a.jobPosting.ownerId = :ownerId ORDER BY a.createdAt DESC")
    List<Application> findAllOwned(@Param("ownerId") Long ownerId);

    Optional<Application> findByIdAndJobPostingId(Long id, Long jobPostingId);

    Optional<Application> findByIdAndJobPostingOwnerId(Long id, Long ownerId);

    /** Gerçek başvurular: SAVED (henüz başvurulmamış) kayıtlar hariç; ilan tek sorguda gelir (N+1 yok). */
    @Query("SELECT a FROM Application a JOIN FETCH a.jobPosting WHERE a.jobPosting.ownerId = :ownerId AND a.status <> com.careerpilot.job.ApplicationStatus.SAVED")
    List<Application> findAllSubmitted(@Param("ownerId") Long ownerId);

    @Query("""
            SELECT a FROM Application a JOIN FETCH a.jobPosting
            WHERE a.jobPosting.ownerId = :ownerId AND a.status <> com.careerpilot.job.ApplicationStatus.SAVED
            ORDER BY a.createdAt DESC, a.id DESC
            """)
    List<Application> findRecentSubmitted(@Param("ownerId") Long ownerId, Pageable pageable);

    @Query("""
            SELECT DISTINCT a.jobPosting.id FROM Application a
            WHERE a.jobPosting.id IN :jobIds AND a.status <> com.careerpilot.job.ApplicationStatus.SAVED
            """)
    List<Long> findSubmittedJobPostingIds(@Param("jobIds") Collection<Long> jobIds);

    long countByJobPostingOwnerIdAndStatusNot(Long ownerId, ApplicationStatus status);

    long countByJobPostingOwnerIdAndStatusIn(Long ownerId, Collection<ApplicationStatus> statuses);
}
