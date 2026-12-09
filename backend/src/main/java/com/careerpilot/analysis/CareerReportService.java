package com.careerpilot.analysis;

import com.careerpilot.ai.OpenRouterClient;
import com.careerpilot.ai.OpenRouterProperties;
import com.careerpilot.ai.dto.AiCompletionRequest;
import com.careerpilot.ai.dto.AiCompletionResult;
import com.careerpilot.ai.prompt.CareerReportPromptV1;
import com.careerpilot.ai.schema.CareerReportExtractionResult;
import com.careerpilot.ai.schema.CareerReportExtractionResult.ReportItem;
import com.careerpilot.ai.schema.CareerReportValidator;
import com.careerpilot.analysis.dto.CareerReportResponse;
import com.careerpilot.analysis.dto.CareerReportResponse.Snapshot;
import com.careerpilot.analysis.dto.CareerReportResponse.Summary;
import com.careerpilot.analysis.dto.RejectionAnalysisResponse;
import com.careerpilot.analysis.dto.SkillGapResponse;
import com.careerpilot.analysis.dto.SkillGapResponse.SkillDemand;
import com.careerpilot.common.BadRequestException;
import com.careerpilot.common.CurrentUser;
import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.job.ApplicationService;
import com.careerpilot.job.ApplicationStatus;
import com.careerpilot.job.dto.ApplicationResponse;
import com.careerpilot.profile.ProfileService;
import com.careerpilot.profile.Resume;
import com.careerpilot.profile.ResumeRepository;
import com.careerpilot.profile.ResumeType;
import com.careerpilot.profile.SkillRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Kişiselleştirilmiş kariyer raporu. YALNIZCA kullanıcı talep edince AI çağrılır; aynı veri/model/prompt için kayıtlı
 * rapor önbellekten döner (AI çağrısı yok, {@code force=true} ile yeniden üretilir). Rapor tarihli kaydedilir ve
 * geçmişten görüntülenir. Deterministik veri özeti AI'ya verilir; AI'nın özette olmayan bir yetkinliği "açık" diye
 * raporlaması backend'de elenir (uydurma önleme).
 */
@Service
public class CareerReportService {

    private final CareerReportRepository repository;
    private final MarketSkillGapService skillGapService;
    private final RejectionAnalysisService rejectionService;
    private final ApplicationService applicationService;
    private final ProfileSnapshotBuilder profileSnapshotBuilder;
    private final ProfileService profileService;
    private final ResumeRepository resumeRepository;
    private final SkillRepository skillRepository;
    private final OpenRouterClient openRouterClient;
    private final OpenRouterProperties openRouterProperties;
    private final CareerReportPromptV1 promptTemplate;
    private final CareerReportValidator validator;
    private final CurrentUser currentUser;
    private final ObjectMapper objectMapper;

    public CareerReportService(CareerReportRepository repository, MarketSkillGapService skillGapService,
            RejectionAnalysisService rejectionService, ApplicationService applicationService,
            ProfileSnapshotBuilder profileSnapshotBuilder, ProfileService profileService, ResumeRepository resumeRepository,
            SkillRepository skillRepository, OpenRouterClient openRouterClient, OpenRouterProperties openRouterProperties,
            CareerReportPromptV1 promptTemplate, CareerReportValidator validator, CurrentUser currentUser,
            ObjectMapper objectMapper) {
        this.repository = repository;
        this.skillGapService = skillGapService;
        this.rejectionService = rejectionService;
        this.applicationService = applicationService;
        this.profileSnapshotBuilder = profileSnapshotBuilder;
        this.profileService = profileService;
        this.resumeRepository = resumeRepository;
        this.skillRepository = skillRepository;
        this.openRouterClient = openRouterClient;
        this.openRouterProperties = openRouterProperties;
        this.promptTemplate = promptTemplate;
        this.validator = validator;
        this.currentUser = currentUser;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public CareerReportResponse generate(boolean force) {
        var profile = profileService.getOrCreateProfile();
        SkillGapResponse gap = skillGapService.analyze(null, null);
        RejectionAnalysisResponse rejections = rejectionService.analyze();
        List<ApplicationResponse> submitted = applicationService.list(null).stream()
                .filter(a -> a.status() != ApplicationStatus.SAVED).toList();
        int skillCount = skillRepository.findByUserProfileIdOrderByNameAsc(profile.getId()).size();

        if (skillCount == 0 && gap.coverage().analyzedJobs() == 0 && submitted.isEmpty()) {
            throw new BadRequestException(
                    "Not enough data for a report yet. Add skills to your profile, analyze a few saved jobs, or record applications first.");
        }

        List<String> limitations = limitations(skillCount, gap, submitted.size(), rejections);
        Snapshot snapshot = new Snapshot(skillCount, gap.coverage().totalJobs(), gap.coverage().analyzedJobs(),
                submitted.size(), rejections.rejectedCount(),
                (int) submitted.stream().filter(a -> a.status() == ApplicationStatus.INTERVIEW).count(),
                (int) submitted.stream().filter(a -> a.status() == ApplicationStatus.OFFER).count(), limitations);

        Resume master = resumeRepository.findByUserProfileIdAndTypeOrderByVersionDesc(profile.getId(), ResumeType.MASTER)
                .stream().findFirst().orElse(null);
        String profileSummary = profileSnapshotBuilder.build(master);
        String dataSnapshot = describe(snapshot, gap, rejections, profile.getTargetPosition());
        String model = openRouterProperties.getModel();
        String cacheKey = sha256(currentUser.id() + "|" + model + "|" + promptTemplate.version() + "|"
                + sha256(profileSummary) + "|" + sha256(dataSnapshot));

        if (!force) {
            var cached = repository.findFirstByOwnerIdAndCacheKeyOrderByGeneratedAtDesc(currentUser.id(), cacheKey);
            if (cached.isPresent()) {
                return toResponse(cached.get(), true);
            }
        }

        AiCompletionResult completion = openRouterClient.complete(new AiCompletionRequest(
                "career-report", promptTemplate.id(), promptTemplate.version(), promptTemplate.renderSystemPrompt(),
                promptTemplate.renderUserPrompt(Map.of("profileSummary", profileSummary, "dataSnapshot", dataSnapshot))));
        CareerReportExtractionResult validated = guard(validator.parseAndValidate(completion.content()), gap, limitations);

        CareerReport entity = new CareerReport();
        entity.setOwnerId(currentUser.id());
        entity.setGeneratedAt(Instant.now());
        entity.setModelUsed(completion.modelUsed());
        entity.setPromptVersion(promptTemplate.version());
        entity.setCacheKey(cacheKey);
        entity.setInputTokens(completion.inputTokens());
        entity.setOutputTokens(completion.outputTokens());
        entity.setContent(write(validated));
        entity.setDataSnapshot(write(snapshot));
        return toResponse(repository.save(entity), false);
    }

    @Transactional(readOnly = true)
    public List<Summary> list() {
        return repository.findByOwnerIdOrderByGeneratedAtDescIdDesc(currentUser.id()).stream().map(r -> {
            Snapshot s = read(r.getDataSnapshot(), Snapshot.class);
            return new Summary(r.getId(), r.getGeneratedAt(), r.getModelUsed(), s.analyzedJobs(), s.submittedApplications());
        }).toList();
    }

    @Transactional(readOnly = true)
    public CareerReportResponse get(Long id) {
        return toResponse(findOwned(id), false);
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(findOwned(id));
    }

    private CareerReport findOwned(Long id) {
        return repository.findByIdAndOwnerId(id, currentUser.id())
                .orElseThrow(() -> new ResourceNotFoundException("Career report not found: " + id));
    }

    /** Özette bulunmayan yetkinlikleri "öncelikli açık"/"tekrarlayan gereksinim" olarak raporlamayı engeller. */
    private CareerReportExtractionResult guard(CareerReportExtractionResult r, SkillGapResponse gap, List<String> limitations) {
        Set<String> known = gap.skills().stream().map(s -> TechnologyNormalizer.normalize(s.name())).collect(Collectors.toSet());
        List<ReportItem> gaps = r.prioritySkillGaps().stream().filter(i -> known.contains(TechnologyNormalizer.normalize(i.title()))).toList();
        List<ReportItem> recurring = r.recurringMandatoryRequirements().stream()
                .filter(i -> known.contains(TechnologyNormalizer.normalize(i.title()))).toList();
        List<String> merged = new ArrayList<>(limitations);
        r.dataLimitations().stream().filter(l -> !merged.contains(l)).forEach(merged::add);
        return new CareerReportExtractionResult(r.currentCareerPosition(), r.strengths(), gaps, recurring,
                r.suitableTargetRoles(), r.applicationStrategy(), r.learningPriorities(), r.nextActions(), merged);
    }

    private List<String> limitations(int skillCount, SkillGapResponse gap, int submitted, RejectionAnalysisResponse rej) {
        List<String> list = new ArrayList<>();
        if (skillCount == 0) {
            list.add("Your skill inventory is empty, so strengths and gaps cannot be assessed.");
        }
        if (gap.coverage().analyzedJobs() == 0) {
            list.add("No saved job posting has an AI analysis yet; skill-demand and gap sections are unavailable.");
        } else if (gap.insufficientData()) {
            list.add("Only " + gap.coverage().analyzedJobs() + " analyzed job posting(s): demand frequencies are anecdotal.");
        }
        if (submitted == 0) {
            list.add("No submitted applications are recorded, so no application-strategy evidence exists.");
        }
        if (rej.rejectedCount() > 0 && rej.reasonNotRecordedCount() == rej.rejectedCount()) {
            list.add("None of your rejections has a company-stated reason recorded; causes are unknown.");
        }
        list.add("Job postings are only those you saved yourself; this is not a market-wide view.");
        return list;
    }

    private String describe(Snapshot s, SkillGapResponse gap, RejectionAnalysisResponse rej, String targetRole) {
        StringBuilder sb = new StringBuilder();
        sb.append("Target position: ").append(targetRole == null ? "not set" : targetRole).append('\n');
        sb.append("Skills in inventory: ").append(s.skillCount()).append('\n');
        sb.append("Saved job postings: ").append(s.totalJobs()).append(", analyzed: ").append(s.analyzedJobs()).append('\n');
        sb.append("Submitted applications: ").append(s.submittedApplications()).append(" (interview stage: ")
                .append(s.interviewApplications()).append(", offers: ").append(s.offerApplications())
                .append(", rejected: ").append(s.rejectedApplications()).append(", awaiting any response: ")
                .append(rej.noResponseCount()).append(")\n");
        if (gap.targetRole().targetRole() != null) {
            sb.append("Postings matching the target position: ").append(gap.targetRole().matchingJobs())
                    .append(", average technical match score of analyzed ones: ")
                    .append(gap.targetRole().averageTechnicalScore() == null ? "n/a" : gap.targetRole().averageTechnicalScore())
                    .append('\n');
        }
        sb.append("Skill demand (name | in postings | mandatory | preferred | classification | candidate level):\n");
        for (SkillDemand d : gap.skills().stream().limit(20).toList()) {
            sb.append("- ").append(d.name()).append(" | ").append(d.occurrenceCount()).append(" | ")
                    .append(d.mandatoryCount()).append(" | ").append(d.preferredCount()).append(" | ")
                    .append(d.classification()).append(" | ")
                    .append(d.userLevel() == null ? "not in inventory" : d.userLevel() + "/5").append('\n');
        }
        sb.append("Company-stated rejection reasons (only those the candidate recorded):\n");
        if (rej.statedReasons().isEmpty()) {
            sb.append("- none recorded\n");
        }
        rej.statedReasons().forEach(r -> sb.append("- ").append(r.reason().name().toLowerCase(Locale.ROOT)).append(": ")
                .append(r.count()).append('\n'));
        sb.append("Known data limitations:\n");
        s.limitations().forEach(l -> sb.append("- ").append(l).append('\n'));
        return sb.toString();
    }

    private CareerReportResponse toResponse(CareerReport r, boolean cached) {
        return new CareerReportResponse(r.getId(), r.getGeneratedAt(), r.getModelUsed(), r.getPromptVersion(), cached,
                read(r.getContent(), CareerReportExtractionResult.class), read(r.getDataSnapshot(), Snapshot.class),
                CareerReportResponse.DISCLAIMER);
    }

    private String write(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not serialize career report", ex);
        }
    }

    private <T> T read(String json, Class<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (Exception ex) {
            throw new IllegalStateException("Stored career report is not valid JSON", ex);
        }
    }

    private String sha256(String input) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available on this JVM", ex);
        }
    }
}
