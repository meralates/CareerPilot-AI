package com.careerpilot.network;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InteractionRepository extends JpaRepository<Interaction, Long> {
    List<Interaction> findByContactIdOrderByInteractionDateDesc(Long contactId);

    void deleteByContactId(Long contactId);
}
