package com.careerpilot.profile.dto;

import com.careerpilot.profile.Project;
import com.careerpilot.profile.ProjectStatus;
import java.util.List;

public record ProjectResponse(
        Long id,
        String name,
        String description,
        ProjectStatus status,
        String techStack,
        String architectureNotes,
        String responsibilities,
        String challenges,
        String evidenceUrl,
        String demoUrl,
        List<EntitySummary> relatedSkills) {

    public static ProjectResponse from(Project project) {
        List<EntitySummary> skills = project.getRelatedSkills().stream()
                .map(skill -> new EntitySummary(skill.getId(), skill.getName()))
                .sorted((a, b) -> a.name().compareToIgnoreCase(b.name()))
                .toList();
        return new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.getStatus(),
                project.getTechStack(),
                project.getArchitectureNotes(),
                project.getResponsibilities(),
                project.getChallenges(),
                project.getEvidenceUrl(),
                project.getDemoUrl(),
                skills);
    }
}
