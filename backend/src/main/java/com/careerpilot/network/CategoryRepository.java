package com.careerpilot.network;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    List<Category> findAllByOwnerIdOrderByNameAsc(Long ownerId);

    Optional<Category> findByOwnerIdAndNameIgnoreCase(Long ownerId, String name);

    Optional<Category> findByIdAndOwnerId(Long id, Long ownerId);

    List<Category> findByIdInAndOwnerId(java.util.Collection<Long> ids, Long ownerId);
}
