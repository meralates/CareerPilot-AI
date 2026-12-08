package com.careerpilot.network;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContactRepository extends JpaRepository<Contact, Long> {

    @Query("""
            SELECT c FROM Contact c
            WHERE (:search IS NULL
                   OR LOWER(c.fullName) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%'))
                   OR LOWER(c.company) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')))
            ORDER BY c.fullName ASC
            """)
    List<Contact> search(@Param("search") String search);

    List<Contact> findByCompanyIgnoreCaseOrderByFullNameAsc(String company);

    @Query("""
            SELECT c FROM Contact c JOIN c.categories cat
            WHERE cat.id = :categoryId
            ORDER BY c.fullName ASC
            """)
    List<Contact> findByCategoryId(@Param("categoryId") Long categoryId);
}
