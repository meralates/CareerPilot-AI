package com.careerpilot.network;

import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import java.util.Collection;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InteractionRepository extends JpaRepository<Interaction, Long> {
    List<Interaction> findByContactIdOrderByInteractionDateDesc(Long contactId);

    void deleteByContactId(Long contactId);

    @Query("""
            SELECT i FROM Interaction i JOIN FETCH i.contact
            WHERE i.contact.ownerId = :ownerId AND i.followUpDate BETWEEN :from AND :to
            ORDER BY i.followUpDate ASC, i.id ASC
            """)
    List<Interaction> findFollowUpsBetween(@Param("ownerId") Long ownerId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            SELECT i FROM Interaction i JOIN FETCH i.contact
            WHERE i.contact.ownerId = :ownerId AND i.followUpDate IS NOT NULL
            ORDER BY i.followUpDate ASC, i.id ASC
            """)
    List<Interaction> findAllWithFollowUp(@Param("ownerId") Long ownerId);

    List<Interaction> findByContactIdIn(Collection<Long> contactIds);
}
