package com.careerpilot.profile;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SkillResourceRepository extends JpaRepository<SkillResource, Long> {
    List<SkillResource> findBySkillIdOrderByIdAsc(Long skillId);

    void deleteBySkillId(Long skillId);
}
