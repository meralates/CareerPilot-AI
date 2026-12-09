package com.careerpilot.roadmap.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/** {@code skillId} verilirse envanterdeki yetkinlik kullanılır (sahiplik doğrulanır); yoksa {@code skillName} zorunludur. */
public record SkillTargetRequest(
        Long skillId, @Size(max = 100) String skillName, @Min(1) @Max(5) Short desiredLevel) {
}
