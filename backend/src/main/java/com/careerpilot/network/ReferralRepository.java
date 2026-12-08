package com.careerpilot.network;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReferralRepository extends JpaRepository<Referral, Long> {
    List<Referral> findByContactIdOrderByCreatedAtDesc(Long contactId);

    void deleteByContactId(Long contactId);
}
