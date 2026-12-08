package com.careerpilot.ai.schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Kasıtlı olarak bir "level"/"proficiency" alanı YOKTUR — teknik yetkinlik seviyesi AI
 * tarafından kanıtsız belirlenemez (bkz. CLAUDE.md). Seviye her zaman kullanıcı tarafından,
 * onay ekranında girilir. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SkillItem(String name, String category, String evidence) {
}
