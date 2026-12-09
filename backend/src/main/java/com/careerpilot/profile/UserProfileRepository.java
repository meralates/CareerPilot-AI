package com.careerpilot.profile;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {

    java.util.Optional<UserProfile> findByUserId(Long userId);
}
