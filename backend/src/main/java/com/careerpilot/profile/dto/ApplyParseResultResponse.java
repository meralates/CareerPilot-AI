package com.careerpilot.profile.dto;

public record ApplyParseResultResponse(
        int educationCreated,
        int workExperienceCreated,
        int certificatesCreated,
        int skillsCreated,
        int projectsCreated,
        int languagesCreated) {
}
