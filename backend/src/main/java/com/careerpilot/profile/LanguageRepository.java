package com.careerpilot.profile;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LanguageRepository extends JpaRepository<Language, Long> {
    List<Language> findByUserProfileIdOrderByNameAsc(Long userProfileId);

    Optional<Language> findByIdAndUserProfileId(Long id, Long userProfileId);
}
