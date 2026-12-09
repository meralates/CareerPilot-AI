package com.careerpilot.network;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContactRepository extends JpaRepository<Contact, Long> {

    @Query("""
            SELECT c FROM Contact c
            WHERE c.ownerId = :ownerId AND (:search IS NULL
                   OR LOWER(c.fullName) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%'))
                   OR LOWER(c.company) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')))
            ORDER BY c.fullName ASC
            """)
    List<Contact> search(@Param("ownerId") Long ownerId, @Param("search") String search);

    List<Contact> findByOwnerIdAndCompanyIgnoreCaseOrderByFullNameAsc(Long ownerId, String company);

    java.util.Optional<Contact> findByIdAndOwnerId(Long id, Long ownerId);

    @Query("""
            SELECT c FROM Contact c JOIN c.categories cat
            WHERE cat.id = :categoryId AND c.ownerId = :ownerId
            ORDER BY c.fullName ASC
            """)
    List<Contact> findByCategoryId(@Param("ownerId") Long ownerId, @Param("categoryId") Long categoryId);
}
