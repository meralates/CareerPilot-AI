package com.careerpilot.profile.dto;

import com.careerpilot.profile.SkillResource;

public record SkillResourceResponse(Long id, String title, String url, String notes) {

    public static SkillResourceResponse from(SkillResource resource) {
        return new SkillResourceResponse(resource.getId(), resource.getTitle(), resource.getUrl(), resource.getNotes());
    }
}
