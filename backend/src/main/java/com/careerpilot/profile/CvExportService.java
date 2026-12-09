package com.careerpilot.profile;

import com.careerpilot.common.BadRequestException;
import com.careerpilot.profile.dto.CvExportRequest;
import com.careerpilot.profile.dto.CvExportRequest.Section;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.poi.util.Units;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Profildeki yapılandırılmış verilerden düzenlenebilir, tek sütunlu ve ATS dostu (tablo/metin kutusu
 * yok, standart başlıklar) bir .docx üretir. Master/Application CV dosyalarına dokunmaz, AI çağrısı
 * yapmaz; yalnızca kayıtlı gerçek verileri yazar. Beceri SEVİYELERİ (öz değerlendirme) CV'ye yazılmaz.
 */
@Service
public class CvExportService {

    public static final String DOCX_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
    private static final String FONT = "Calibri";
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    private final ProfileService profileService;
    private final ProfilePhotoService photoService;
    private final ProfileSummaryGenerator summaryGenerator;
    private final WorkExperienceRepository workExperiences;
    private final EducationRepository educations;
    private final SkillRepository skills;
    private final ProjectRepository projects;
    private final CertificateRepository certificates;
    private final LanguageRepository languages;

    public CvExportService(ProfileService profileService, ProfilePhotoService photoService,
            ProfileSummaryGenerator summaryGenerator, WorkExperienceRepository workExperiences,
            EducationRepository educations, SkillRepository skills, ProjectRepository projects,
            CertificateRepository certificates, LanguageRepository languages) {
        this.profileService = profileService;
        this.photoService = photoService;
        this.summaryGenerator = summaryGenerator;
        this.workExperiences = workExperiences;
        this.educations = educations;
        this.skills = skills;
        this.projects = projects;
        this.certificates = certificates;
        this.languages = languages;
    }

    @Transactional(readOnly = true)
    public byte[] export(CvExportRequest request) {
        UserProfile profile = profileService.getOrCreateProfile();
        if (profile.getFullName() == null || profile.getFullName().isBlank()) {
            throw new BadRequestException("Add your name to your profile before exporting a CV");
        }
        Long id = profile.getId();
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            header(doc, profile, request);

            if (request.includes(Section.SUMMARY)) {
                String summary = profile.getProfessionalSummary() != null
                        ? profile.getProfessionalSummary() : summaryGenerator.generate(profile);
                if (summary != null) {
                    heading(doc, "Professional Summary");
                    text(doc, summary, false);
                }
            }
            if (request.includes(Section.EXPERIENCE)) {
                List<WorkExperience> list = workExperiences.findByUserProfileIdOrderByStartDateDesc(id);
                if (!list.isEmpty()) {
                    heading(doc, "Work Experience");
                    for (WorkExperience w : list) {
                        text(doc, w.getTitle() + " — " + w.getCompany(), true);
                        text(doc, range(w.getStartDate(), w.isCurrent() ? null : w.getEndDate(), w.isCurrent()), false);
                        optional(doc, w.getDescription());
                    }
                }
            }
            if (request.includes(Section.EDUCATION)) {
                List<Education> list = educations.findByUserProfileIdOrderByStartDateDesc(id);
                if (!list.isEmpty()) {
                    heading(doc, "Education");
                    for (Education e : list) {
                        String degree = join(", ", e.getDegree(), e.getFieldOfStudy());
                        text(doc, degree.isEmpty() ? e.getInstitution() : degree + " — " + e.getInstitution(), true);
                        String dates = range(e.getStartDate(), e.getEndDate(), false);
                        if (!dates.isEmpty()) {
                            text(doc, dates, false);
                        }
                        optional(doc, e.getDescription());
                    }
                }
            }
            if (request.includes(Section.SKILLS)) {
                Map<String, List<String>> byCategory = new LinkedHashMap<>();
                for (Skill s : skills.findByUserProfileIdOrderByNameAsc(id)) {
                    String cat = s.getCategory() == null || s.getCategory().isBlank() ? "Other" : s.getCategory();
                    byCategory.computeIfAbsent(cat, k -> new ArrayList<>()).add(s.getName());
                }
                if (!byCategory.isEmpty()) {
                    heading(doc, "Technical Skills");
                    byCategory.forEach((cat, names) -> text(doc, cat + ": " + String.join(", ", names), false));
                }
            }
            if (request.includes(Section.PROJECTS)) {
                Set<Long> selected = request.projectIds() == null ? null : Set.copyOf(request.projectIds());
                List<Project> list = projects.findByUserProfileIdOrderByNameAsc(id).stream()
                        .filter(p -> selected == null || selected.contains(p.getId())).toList();
                if (!list.isEmpty()) {
                    heading(doc, "Selected Projects");
                    for (Project p : list) {
                        text(doc, p.getName(), true);
                        optional(doc, p.getDescription());
                        if (p.getTechStack() != null && !p.getTechStack().isBlank()) {
                            text(doc, "Technologies: " + p.getTechStack(), false);
                        }
                        if (p.getEvidenceUrl() != null && !p.getEvidenceUrl().isBlank()) {
                            text(doc, p.getEvidenceUrl(), false);
                        }
                    }
                }
            }
            if (request.includes(Section.CERTIFICATIONS)) {
                List<Certificate> list = certificates.findByUserProfileIdOrderByIssueDateDesc(id);
                if (!list.isEmpty()) {
                    heading(doc, "Certifications");
                    for (Certificate c : list) {
                        String when = c.getIssueDate() == null ? null : c.getIssueDate().format(MONTH);
                        text(doc, join(" — ", c.getName(), c.getIssuingOrganization(), when), false);
                    }
                }
            }
            if (request.includes(Section.LANGUAGES)) {
                List<Language> list = languages.findByUserProfileIdOrderByNameAsc(id);
                if (!list.isEmpty()) {
                    heading(doc, "Languages");
                    text(doc, list.stream()
                            .map(l -> l.getName() + " (" + l.getProficiency().name().toLowerCase(Locale.ROOT).replace('_', ' ') + ")")
                            .collect(Collectors.joining(", ")), false);
                }
            }
            if (request.includes(Section.LINKS)) {
                List<String> links = new ArrayList<>();
                addLink(links, "LinkedIn", profile.getLinkedinUrl());
                addLink(links, "GitHub", profile.getGithubUrl());
                addLink(links, "Website", profile.getWebsiteUrl());
                if (!links.isEmpty()) {
                    heading(doc, "Professional Links");
                    links.forEach(l -> text(doc, l, false));
                }
            }
            doc.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Could not generate the CV document", ex);
        }
    }

    private void header(XWPFDocument doc, UserProfile profile, CvExportRequest request) throws IOException {
        if (request.wantsPhoto()) {
            photoService.read(profile).ifPresent(photo -> {
                XWPFParagraph p = doc.createParagraph();
                p.setAlignment(ParagraphAlignment.CENTER);
                try {
                    p.createRun().addPicture(new ByteArrayInputStream(photo.content()),
                            "image/png".equals(photo.contentType()) ? XWPFDocument.PICTURE_TYPE_PNG : XWPFDocument.PICTURE_TYPE_JPEG,
                            "profile-photo", Units.toEMU(90), Units.toEMU(90));
                } catch (Exception ex) {
                    // Fotoğraf eklenemezse CV yine de üretilir.
                }
            });
        }
        XWPFParagraph name = doc.createParagraph();
        name.setAlignment(ParagraphAlignment.CENTER);
        XWPFRun nameRun = name.createRun();
        nameRun.setText(profile.getFullName());
        style(nameRun, 20, true);
        if (profile.getTargetPosition() != null && !profile.getTargetPosition().isBlank()) {
            XWPFParagraph title = doc.createParagraph();
            title.setAlignment(ParagraphAlignment.CENTER);
            XWPFRun run = title.createRun();
            run.setText(profile.getTargetPosition());
            style(run, 12, false);
        }
        String contact = join(" | ", profile.getEmail(), profile.getPhone(), profile.getLocation());
        if (!contact.isEmpty()) {
            XWPFParagraph p = doc.createParagraph();
            p.setAlignment(ParagraphAlignment.CENTER);
            XWPFRun run = p.createRun();
            run.setText(contact);
            style(run, 10, false);
        }
    }

    private static void heading(XWPFDocument doc, String title) {
        XWPFParagraph p = doc.createParagraph();
        p.setSpacingBefore(240);
        p.setBorderBottom(org.apache.poi.xwpf.usermodel.Borders.SINGLE);
        XWPFRun run = p.createRun();
        run.setText(title.toUpperCase(Locale.ROOT));
        style(run, 12, true);
    }

    private static void text(XWPFDocument doc, String value, boolean bold) {
        XWPFParagraph p = doc.createParagraph();
        p.setSpacingAfter(40);
        XWPFRun run = p.createRun();
        run.setText(value);
        style(run, 10.5, bold);
    }

    private static void optional(XWPFDocument doc, String value) {
        if (value != null && !value.isBlank()) {
            text(doc, value.strip(), false);
        }
    }

    private static void style(XWPFRun run, double size, boolean bold) {
        run.setFontFamily(FONT);
        run.setFontSize(size);
        run.setBold(bold);
    }

    private static String range(LocalDate start, LocalDate end, boolean current) {
        String from = start == null ? null : start.format(MONTH);
        String to = current ? "Present" : (end == null ? null : end.format(MONTH));
        if (from == null && to == null) {
            return "";
        }
        return from == null ? to : (to == null ? from : from + " – " + to);
    }

    private static void addLink(List<String> links, String label, String url) {
        if (url != null && !url.isBlank()) {
            links.add(label + ": " + url);
        }
    }

    private static String join(String separator, String... parts) {
        return java.util.Arrays.stream(parts).filter(p -> p != null && !p.isBlank()).collect(Collectors.joining(separator));
    }
}
