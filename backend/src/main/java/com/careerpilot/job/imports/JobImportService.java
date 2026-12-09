package com.careerpilot.job.imports;

import com.careerpilot.common.CurrentUser;
import com.careerpilot.job.ImportOrigin;
import com.careerpilot.job.JobPosting;
import com.careerpilot.job.JobPostingRepository;
import com.careerpilot.job.JobPostingService;
import com.careerpilot.job.WorkMode;
import com.careerpilot.job.dto.JobPostingRequest;
import com.careerpilot.job.dto.JobPostingResponse;
import com.careerpilot.job.imports.JobImportDtos.CommitResponse;
import com.careerpilot.job.imports.JobImportDtos.CreatedRow;
import com.careerpilot.job.imports.JobImportDtos.FailedRow;
import com.careerpilot.job.imports.JobImportDtos.PreviewResponse;
import com.careerpilot.job.imports.JobImportDtos.PreviewRow;
import com.careerpilot.job.imports.JobImportDtos.RowStatus;
import com.careerpilot.job.imports.JobImportDtos.SkippedRow;
import com.careerpilot.profile.EmploymentType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bulk Job Import: JSON/CSV → doğrulama → mükerrer tespiti → kayıt. Hiçbir AI çağrısı yapmaz ve hiçbir
 * analiz başlatmaz; kaydedilen ilanlar yalnızca "Saved Jobs" olur (başvuru sayılmaz). Mükerrer = aynı
 * (normalize) URL veya aynı şirket+pozisyon+lokasyon; hem mevcut kayıtlara hem dosya içine karşı kontrol edilir.
 */
@Service
public class JobImportService {

    private static final int FIELD_MAX_COMPANY = 150;

    private final JobImportParser parser;
    private final JobPostingService jobPostingService;
    private final JobPostingRepository jobPostingRepository;
    private final CurrentUser currentUser;

    public JobImportService(JobImportParser parser, JobPostingService jobPostingService,
            JobPostingRepository jobPostingRepository, CurrentUser currentUser) {
        this.parser = parser;
        this.jobPostingService = jobPostingService;
        this.jobPostingRepository = jobPostingRepository;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public PreviewResponse preview(String format, String content) {
        List<Evaluated> evaluated = evaluate(parser.parse(format, content));
        List<PreviewRow> rows = evaluated.stream().map(this::toPreviewRow).toList();
        return new PreviewResponse(rows.size(),
                (int) rows.stream().filter(r -> r.status() == RowStatus.VALID).count(),
                (int) rows.stream().filter(r -> r.status() == RowStatus.INVALID).count(),
                (int) rows.stream().filter(r -> r.status() == RowStatus.DUPLICATE).count(),
                rows);
    }

    @Transactional
    public CommitResponse commit(String format, String content, boolean includeDuplicates) {
        List<Evaluated> evaluated = evaluate(parser.parse(format, content));
        List<CreatedRow> created = new ArrayList<>();
        List<SkippedRow> skipped = new ArrayList<>();
        List<FailedRow> failed = new ArrayList<>();
        for (Evaluated row : evaluated) {
            if (row.errors().isEmpty() && row.request() != null) {
                if (row.duplicateOf() != null && !includeDuplicates) {
                    skipped.add(new SkippedRow(row.rowNumber(), row.request().company(), row.request().position(),
                            "Duplicate of " + row.duplicateOf()));
                    continue;
                }
                JobPostingResponse saved = jobPostingService.create(row.request(), ImportOrigin.BULK_IMPORT, null);
                created.add(new CreatedRow(row.rowNumber(), saved.id(), saved.company(), saved.position()));
            } else {
                failed.add(new FailedRow(row.rowNumber(), row.errors()));
            }
        }
        return new CommitResponse(evaluated.size(), created.size(), skipped.size(), failed.size(), created, skipped, failed, false);
    }

    public String sample(String format) {
        if ("CSV".equalsIgnoreCase(format)) {
            return """
                    company,position,location,workMode,employmentType,seniority,url,deadline,source,experienceRequirements,technicalRequirements,description
                    Example Corp,Backend Engineer,Istanbul,HYBRID,FULL_TIME,Mid,https://example.com/jobs/backend-1,2027-01-31,Company site,3+ years backend,Java;Spring Boot;PostgreSQL,"We are looking for a backend engineer. Required: Java, Spring Boot. Nice to have: Docker."
                    Sample Labs,Frontend Developer,Remote,REMOTE,CONTRACT,Senior,,,LinkedIn,5+ years frontend,React;TypeScript,Build and maintain our React application.
                    """;
        }
        return """
                {
                  "jobs": [
                    { "company": "Example Corp", "position": "Backend Engineer", "location": "Istanbul",
                      "workMode": "HYBRID", "employmentType": "FULL_TIME", "seniority": "Mid",
                      "url": "https://example.com/jobs/backend-1", "deadline": "2027-01-31", "source": "Company site",
                      "experienceRequirements": "3+ years backend",
                      "technicalRequirements": ["Java", "Spring Boot", "PostgreSQL"],
                      "description": "We are looking for a backend engineer. Required: Java, Spring Boot. Nice to have: Docker." },
                    { "company": "Sample Labs", "position": "Frontend Developer", "location": "Remote",
                      "workMode": "REMOTE", "employmentType": "CONTRACT", "seniority": "Senior", "source": "LinkedIn",
                      "technicalRequirements": ["React", "TypeScript"],
                      "description": "Build and maintain our React application." }
                  ]
                }
                """;
    }

    // ------------------------------------------------------------------ evaluation

    private List<Evaluated> evaluate(List<ImportRow> rows) {
        Map<String, String> seenKeys = new HashMap<>();
        Map<String, String> seenUrls = new HashMap<>();
        for (JobPosting existing : jobPostingRepository.search(currentUser.id(), null, null, (WorkMode) null, Pageable.unpaged())) {
            seenKeys.putIfAbsent(identityKey(existing.getCompany(), existing.getPosition(), existing.getLocation()),
                    "saved job #" + existing.getId());
            if (existing.getUrl() != null && !existing.getUrl().isBlank()) {
                seenUrls.putIfAbsent(normalizeUrl(existing.getUrl()), "saved job #" + existing.getId());
            }
        }
        List<Evaluated> result = new ArrayList<>();
        for (ImportRow row : rows) {
            List<String> errors = new ArrayList<>();
            JobPostingRequest request = toRequest(row.fields(), errors);
            String duplicateOf = null;
            if (errors.isEmpty()) {
                String key = identityKey(request.company(), request.position(), request.location());
                String urlKey = request.url() == null || request.url().isBlank() ? null : normalizeUrl(request.url());
                duplicateOf = urlKey != null && seenUrls.containsKey(urlKey) ? seenUrls.get(urlKey) : seenKeys.get(key);
                String label = "row " + row.rowNumber();
                seenKeys.putIfAbsent(key, label);
                if (urlKey != null) {
                    seenUrls.putIfAbsent(urlKey, label);
                }
            }
            result.add(new Evaluated(row.rowNumber(), request, errors, duplicateOf));
        }
        return result;
    }

    private PreviewRow toPreviewRow(Evaluated e) {
        RowStatus status = !e.errors().isEmpty() ? RowStatus.INVALID : e.duplicateOf() != null ? RowStatus.DUPLICATE : RowStatus.VALID;
        return new PreviewRow(e.rowNumber(), status, e.request() == null ? null : e.request().company(),
                e.request() == null ? null : e.request().position(), e.request() == null ? null : e.request().location(),
                e.errors(), e.duplicateOf());
    }

    private JobPostingRequest toRequest(Map<String, String> f, List<String> errors) {
        String company = value(f, "company");
        String position = value(f, "position");
        String fullText = value(f, "fulltext");
        require(company, "company", FIELD_MAX_COMPANY, errors);
        require(position, "position", 150, errors);
        if (fullText == null) {
            errors.add("description is required (the job text is needed for analysis).");
        }
        limit(value(f, "seniority"), "seniority", 50, errors);
        limit(value(f, "location"), "location", 150, errors);
        limit(value(f, "url"), "url", 500, errors);
        limit(value(f, "source"), "source", 100, errors);
        WorkMode workMode = parseWorkMode(value(f, "workmode"), errors);
        EmploymentType employmentType = parseEmployment(value(f, "employmenttype"), errors);
        LocalDate deadline = parseDate(value(f, "deadline"), errors);
        BigDecimal salary = parseSalary(value(f, "salary"), errors);
        List<String> technical = splitList(value(f, "technicalrequirements"));
        if (!errors.isEmpty()) {
            return null;
        }
        return new JobPostingRequest(company, position, value(f, "seniority"), value(f, "location"), workMode,
                value(f, "url"), fullText, salary, deadline, employmentType, value(f, "experiencerequirements"),
                technical, value(f, "source"));
    }

    private String value(Map<String, String> fields, String key) {
        String v = fields.get(key);
        return v == null || v.isBlank() ? null : v.trim();
    }

    private void require(String value, String name, int max, List<String> errors) {
        if (value == null) {
            errors.add(name + " is required.");
        } else {
            limit(value, name, max, errors);
        }
    }

    private void limit(String value, String name, int max, List<String> errors) {
        if (value != null && value.length() > max) {
            errors.add(name + " is longer than " + max + " characters.");
        }
    }

    private WorkMode parseWorkMode(String raw, List<String> errors) {
        if (raw == null) {
            return null;
        }
        String key = raw.toUpperCase(Locale.ROOT).replaceAll("[^A-Z]", "");
        return switch (key) {
            case "REMOTE" -> WorkMode.REMOTE;
            case "HYBRID" -> WorkMode.HYBRID;
            case "ONSITE", "OFFICE", "INOFFICE" -> WorkMode.ON_SITE;
            default -> {
                errors.add("workMode \"" + raw + "\" is not valid (use REMOTE, HYBRID or ON_SITE).");
                yield null;
            }
        };
    }

    private EmploymentType parseEmployment(String raw, List<String> errors) {
        if (raw == null) {
            return null;
        }
        try {
            return EmploymentType.valueOf(raw.toUpperCase(Locale.ROOT).replaceAll("[^A-Z]+", "_"));
        } catch (IllegalArgumentException ex) {
            errors.add("employmentType \"" + raw + "\" is not valid (use FULL_TIME, PART_TIME, INTERNSHIP, FREELANCE or CONTRACT).");
            return null;
        }
    }

    private LocalDate parseDate(String raw, List<String> errors) {
        if (raw == null) {
            return null;
        }
        try {
            return LocalDate.parse(raw);
        } catch (DateTimeParseException ex) {
            errors.add("deadline \"" + raw + "\" must be a date like 2027-01-31.");
            return null;
        }
    }

    private BigDecimal parseSalary(String raw, List<String> errors) {
        if (raw == null) {
            return null;
        }
        try {
            return new BigDecimal(raw.replace(",", ""));
        } catch (NumberFormatException ex) {
            errors.add("salary \"" + raw + "\" must be a number.");
            return null;
        }
    }

    private List<String> splitList(String raw) {
        if (raw == null) {
            return null;
        }
        return java.util.Arrays.stream(raw.split("[;|]")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public static String identityKey(String company, String position, String location) {
        return norm(company) + "|" + norm(position) + "|" + norm(location);
    }

    private static String norm(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
    }

    public static String normalizeUrl(String url) {
        String u = url.toLowerCase(Locale.ROOT).trim().replaceFirst("^https?://(www\\.)?", "");
        int hash = u.indexOf('#');
        if (hash >= 0) {
            u = u.substring(0, hash);
        }
        return u.replaceAll("/+$", "");
    }

    private record Evaluated(int rowNumber, JobPostingRequest request, List<String> errors, String duplicateOf) {
    }
}
