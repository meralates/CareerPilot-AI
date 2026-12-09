package com.careerpilot.profile;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Profil verisinden deterministik (AI'sız) kariyer özeti üretir. Yalnızca kayıtlı gerçek verilere
 * dayanır: veri yoksa ilgili cümle hiç üretilmez, deneyim/başarı uydurulmaz.
 */
@Component
public class ProfileSummaryGenerator {

    private static final int MIN_SKILL_LEVEL = 3;
    private static final int MAX_SKILLS = 6;

    private final WorkExperienceRepository workExperiences;
    private final SkillRepository skills;
    private final ProjectRepository projects;
    private final EducationRepository educations;
    private final Clock clock;

    public ProfileSummaryGenerator(WorkExperienceRepository workExperiences, SkillRepository skills,
            ProjectRepository projects, EducationRepository educations, Clock clock) {
        this.workExperiences = workExperiences;
        this.skills = skills;
        this.projects = projects;
        this.educations = educations;
        this.clock = clock;
    }

    /** @return özet metni; üretmeye yetecek veri yoksa {@code null}. */
    public String generate(UserProfile profile) {
        Long id = profile.getId();
        List<WorkExperience> work = workExperiences.findByUserProfileIdOrderByStartDateDesc(id);
        StringBuilder sb = new StringBuilder();

        String role = notBlank(profile.getTargetPosition()) ? profile.getTargetPosition()
                : work.stream().map(WorkExperience::getTitle).findFirst().orElse(null);
        if (role != null) {
            sb.append(role).append('.');
        }

        LocalDate today = LocalDate.now(clock);
        LocalDate earliest = work.stream().map(WorkExperience::getStartDate).filter(d -> d != null)
                .min(Comparator.naturalOrder()).orElse(null);
        if (earliest != null) {
            long months = ChronoUnit.MONTHS.between(earliest, today);
            long years = months / 12;
            String span = years >= 1 ? years + (years == 1 ? " year" : "+ years") : "less than a year";
            append(sb, "Professional experience spans " + span + " across " + work.size()
                    + (work.size() == 1 ? " role" : " roles") + ".");
        }

        List<String> topSkills = skills.findByUserProfileIdOrderByNameAsc(id).stream()
                .filter(s -> s.getCurrentLevel() >= MIN_SKILL_LEVEL)
                .sorted(Comparator.comparingInt((Skill s) -> -s.getCurrentLevel()).thenComparing(Skill::getName))
                .limit(MAX_SKILLS).map(Skill::getName).toList();
        if (!topSkills.isEmpty()) {
            append(sb, "Key skills: " + topSkills.stream().collect(Collectors.joining(", ")) + ".");
        }

        int projectCount = projects.findByUserProfileIdOrderByNameAsc(id).size();
        if (projectCount > 0) {
            append(sb, "Portfolio includes " + projectCount + (projectCount == 1 ? " project." : " projects."));
        }

        educations.findByUserProfileIdOrderByStartDateDesc(id).stream().findFirst().ifPresent(e -> {
            String degree = notBlank(e.getDegree()) ? e.getDegree() + ", " : "";
            append(sb, "Education: " + degree + e.getInstitution() + ".");
        });

        return sb.isEmpty() ? null : sb.toString();
    }

    private static void append(StringBuilder sb, String sentence) {
        if (!sb.isEmpty()) {
            sb.append(' ');
        }
        sb.append(sentence);
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
