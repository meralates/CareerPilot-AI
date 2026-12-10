package com.careerpilot.analysis;

import com.careerpilot.ai.PiiRedactor;
import com.careerpilot.profile.Certificate;
import com.careerpilot.profile.CertificateRepository;
import com.careerpilot.profile.Education;
import com.careerpilot.profile.EducationRepository;
import com.careerpilot.profile.Language;
import com.careerpilot.profile.LanguageRepository;
import com.careerpilot.profile.ProfileService;
import com.careerpilot.profile.Project;
import com.careerpilot.profile.ProjectRepository;
import com.careerpilot.profile.Resume;
import com.careerpilot.profile.Skill;
import com.careerpilot.profile.SkillRepository;
import com.careerpilot.profile.UserProfile;
import com.careerpilot.profile.WorkExperience;
import com.careerpilot.profile.WorkExperienceRepository;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * FR-04 profil eşleştirmesi için AI'ye gönderilecek, kullanıcının onaylanmış profil verisini
 * (Master CV metni + Education/WorkExperience/Skill/Project/Certificate/Language) tek bir metin
 * özetine indirger. Bu metnin hash'i {@code JobAnalysis.profileVersionHash} ve önbellek anahtarının
 * bir parçasıdır — herhangi bir alt kayıt değiştiğinde özet de değişir, böylece eski analizler
 * {@code outdated} olarak işaretlenir (bkz. {@link JobAnalysisService}).
 */
@Component
public class ProfileSnapshotBuilder {

    private final ProfileService profileService;
    private final EducationRepository educationRepository;
    private final WorkExperienceRepository workExperienceRepository;
    private final CertificateRepository certificateRepository;
    private final SkillRepository skillRepository;
    private final ProjectRepository projectRepository;
    private final LanguageRepository languageRepository;

    public ProfileSnapshotBuilder(
            ProfileService profileService,
            EducationRepository educationRepository,
            WorkExperienceRepository workExperienceRepository,
            CertificateRepository certificateRepository,
            SkillRepository skillRepository,
            ProjectRepository projectRepository,
            LanguageRepository languageRepository) {
        this.profileService = profileService;
        this.educationRepository = educationRepository;
        this.workExperienceRepository = workExperienceRepository;
        this.certificateRepository = certificateRepository;
        this.skillRepository = skillRepository;
        this.projectRepository = projectRepository;
        this.languageRepository = languageRepository;
    }

    /**
     * Temel özette olmayan ama değişmesi Dashboard analizini geçersiz kılması gereken kullanıcı verileri (profil özeti,
     * portföy proje açıklamaları). Ayrı tutulur ki mevcut analizlerin profil hash'i değişmesin.
     */
    public String supplement() {
        UserProfile profile = profileService.getOrCreateProfile();
        StringBuilder sb = new StringBuilder();
        if (profile.getProfessionalSummary() != null && !profile.getProfessionalSummary().isBlank()) {
            sb.append("\nProfessional summary (from profile): ")
                    .append(PiiRedactor.redact(profile.getProfessionalSummary())).append('\n');
        }
        for (Project project : projectRepository.findByUserProfileIdOrderByNameAsc(profile.getId())) {
            if (project.getDescription() != null && !project.getDescription().isBlank()) {
                sb.append("\nProject description — ").append(project.getName()).append(": ")
                        .append(PiiRedactor.redact(project.getDescription())).append('\n');
            }
        }
        return sb.toString();
    }

    public String build(Resume masterResume) {
        UserProfile profile = profileService.getOrCreateProfile();
        Long profileId = profile.getId();
        StringBuilder sb = new StringBuilder();

        if (profile.getTargetPosition() != null && !profile.getTargetPosition().isBlank()) {
            sb.append("Target position: ").append(profile.getTargetPosition()).append("\n\n");
        }

        if (masterResume != null && masterResume.getExtractedText() != null && !masterResume.getExtractedText().isBlank()) {
            sb.append("Master CV text:\n")
                    .append(PiiRedactor.redact(masterResume.getExtractedText()))
                    .append("\n\n");
        }

        List<Skill> skills = skillRepository.findByUserProfileIdOrderByNameAsc(profileId);
        if (!skills.isEmpty()) {
            sb.append("Technical Skills (self-rated, 0=Not Started .. 5=Expert):\n");
            for (Skill skill : skills) {
                sb.append("- ").append(skill.getName());
                if (skill.getCategory() != null && !skill.getCategory().isBlank()) {
                    sb.append(" [").append(skill.getCategory()).append(']');
                }
                sb.append(" — level ").append(skill.getCurrentLevel()).append("/5");
                if (skill.getNotes() != null && !skill.getNotes().isBlank()) {
                    sb.append(" (").append(skill.getNotes()).append(')');
                }
                sb.append('\n');
            }
            sb.append('\n');
        }

        List<WorkExperience> workExperiences = workExperienceRepository.findByUserProfileIdOrderByStartDateDesc(profileId);
        if (!workExperiences.isEmpty()) {
            sb.append("Work Experience:\n");
            for (WorkExperience work : workExperiences) {
                sb.append("- ").append(work.getTitle()).append(" at ").append(work.getCompany())
                        .append(" (").append(work.getEmploymentType()).append(", ")
                        .append(work.getStartDate()).append(" – ")
                        .append(work.isCurrent() ? "present" : work.getEndDate())
                        .append(")");
                if (work.getDescription() != null && !work.getDescription().isBlank()) {
                    sb.append(": ").append(work.getDescription());
                }
                sb.append('\n');
            }
            sb.append('\n');
        }

        List<Education> educations = educationRepository.findByUserProfileIdOrderByStartDateDesc(profileId);
        if (!educations.isEmpty()) {
            sb.append("Education:\n");
            for (Education education : educations) {
                sb.append("- ").append(education.getDegree() != null ? education.getDegree() + ", " : "")
                        .append(education.getFieldOfStudy() != null ? education.getFieldOfStudy() + ", " : "")
                        .append(education.getInstitution())
                        .append(" (").append(education.getStartDate()).append(" – ").append(education.getEndDate()).append(")")
                        .append('\n');
            }
            sb.append('\n');
        }

        List<Certificate> certificates = certificateRepository.findByUserProfileIdOrderByIssueDateDesc(profileId);
        if (!certificates.isEmpty()) {
            sb.append("Certifications:\n");
            for (Certificate certificate : certificates) {
                sb.append("- ").append(certificate.getName());
                if (certificate.getIssuingOrganization() != null) {
                    sb.append(" — ").append(certificate.getIssuingOrganization());
                }
                if (certificate.getIssueDate() != null) {
                    sb.append(" (").append(certificate.getIssueDate()).append(')');
                }
                sb.append('\n');
            }
            sb.append('\n');
        }

        List<Language> languages = languageRepository.findByUserProfileIdOrderByNameAsc(profileId);
        if (!languages.isEmpty()) {
            sb.append("Languages:\n");
            for (Language language : languages) {
                sb.append("- ").append(language.getName()).append(": ").append(language.getProficiency()).append('\n');
            }
            sb.append('\n');
        }

        List<Project> projects = projectRepository.findByUserProfileIdOrderByNameAsc(profileId);
        if (!projects.isEmpty()) {
            sb.append("Developer Portfolio Projects:\n");
            for (Project project : projects) {
                sb.append("- ").append(project.getName()).append(" (").append(project.getStatus()).append(')');
                if (project.getTechStack() != null && !project.getTechStack().isBlank()) {
                    sb.append(" — tech: ").append(project.getTechStack());
                }
                if (!project.getRelatedSkills().isEmpty()) {
                    // relatedSkills bir HashSet — Skill equals/hashCode override etmediği için
                    // yineleme sırası, aynı veri her yüklendiğinde farklı Skill nesne örneklerinin
                    // varsayılan (identity tabanlı) hashCode'una bağlı olarak DEĞİŞEBİLİR. Bu metnin
                    // hash'i (profileVersionHash) tüm AI özelliklerinin önbellek anahtarının bir
                    // parçası olduğu için, sıralanmamış bir yineleme sahte "outdated" işaretlemelerine
                    // ve gereksiz yeniden analizlere yol açardı — bkz. docs/CHALLENGES.md.
                    sb.append(" — skills: ").append(project.getRelatedSkills().stream()
                            .map(Skill::getName)
                            .sorted()
                            .collect(Collectors.joining(", ")));
                }
                if (project.getResponsibilities() != null && !project.getResponsibilities().isBlank()) {
                    sb.append(". Responsibilities: ").append(project.getResponsibilities());
                }
                sb.append('\n');
            }
        }

        return sb.toString();
    }
}
