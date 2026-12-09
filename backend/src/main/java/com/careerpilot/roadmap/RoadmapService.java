package com.careerpilot.roadmap;

import com.careerpilot.ai.AiException;
import com.careerpilot.ai.OpenRouterClient;
import com.careerpilot.ai.OpenRouterProperties;
import com.careerpilot.ai.dto.AiCompletionRequest;
import com.careerpilot.ai.dto.AiCompletionResult;
import com.careerpilot.ai.prompt.RoadmapPromptV1;
import com.careerpilot.ai.schema.RoadmapExtractionResult;
import com.careerpilot.ai.schema.RoadmapExtractionResult.RawMonthlyPlanItem;
import com.careerpilot.ai.schema.RoadmapExtractionResult.RawPracticalTaskItem;
import com.careerpilot.ai.schema.RoadmapValidator;
import com.careerpilot.analysis.AnalysisStatus;
import com.careerpilot.analysis.BulkJobAnalysisService;
import com.careerpilot.analysis.ProfileSnapshotBuilder;
import com.careerpilot.analysis.dto.BulkJobAnalysisResponse;
import com.careerpilot.analysis.dto.TechnologyFrequency;
import com.careerpilot.common.BadRequestException;
import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.profile.ProfileService;
import com.careerpilot.profile.Project;
import com.careerpilot.profile.ProjectRepository;
import com.careerpilot.profile.Resume;
import com.careerpilot.profile.ResumeRepository;
import com.careerpilot.profile.ResumeType;
import com.careerpilot.profile.Skill;
import com.careerpilot.profile.SkillRepository;
import com.careerpilot.profile.UserProfile;
import com.careerpilot.roadmap.dto.MonthContentResponse;
import com.careerpilot.roadmap.dto.MonthlyPlanResponse;
import com.careerpilot.roadmap.dto.PracticalTaskResponse;
import com.careerpilot.roadmap.dto.RoadmapResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.type.CollectionType;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI Career Roadmap'in tek giriş noktası (FR-07). Hedef pozisyon + doğrulanmış profil özeti
 * (yetkinlik/seviye/portföy) ve — opsiyonel olarak — kullanıcının seçtiği bir Bulk Job Analysis
 * (FR-06) özetini AI'ye göndererek sabit 6 aylık bir gelişim planı üretir. Her ayın betimsel
 * içeriği (objective/prioritySkills/...) doğrulanmış JSON olarak {@code Roadmap.content}'te
 * saklanır; "practical tasks" ise kullanıcının işaretleyebilmesi için ayrı {@link RoadmapTask}
 * satırlarıdır. İlerleme yüzdesi her zaman bu satırlardan backend'de hesaplanır — hiçbir zaman
 * saklanmaz/uydurulmaz. Yetkinlik seviyeleri (bkz. {@code Skill.currentLevel}) bu akışta
 * HİÇBİR ZAMAN otomatik değiştirilmez.
 *
 * <p>Önbellek/outdated/force-reanalysis deseni {@code JobAnalysisService}/{@code
 * CvOptimizationService} ile birebir aynıdır (bkz. V6 migration).
 */
@Service
public class RoadmapService {

    private static final int HORIZON_MONTHS = 6;
    private static final int MAX_DEMAND_ITEMS_IN_PROMPT = 10;

    private final RoadmapRepository roadmapRepository;
    private final RoadmapTaskRepository roadmapTaskRepository;
    private final ProfileService profileService;
    private final com.careerpilot.common.CurrentUser currentUser;
    private final ResumeRepository resumeRepository;
    private final ProfileSnapshotBuilder profileSnapshotBuilder;
    private final SkillRepository skillRepository;
    private final ProjectRepository projectRepository;
    private final BulkJobAnalysisService bulkJobAnalysisService;
    private final OpenRouterClient openRouterClient;
    private final OpenRouterProperties openRouterProperties;
    private final RoadmapPromptV1 promptTemplate;
    private final RoadmapValidator extractionValidator;
    private final ObjectMapper objectMapper;

    public RoadmapService(
            RoadmapRepository roadmapRepository,
            RoadmapTaskRepository roadmapTaskRepository,
            ProfileService profileService,
            com.careerpilot.common.CurrentUser currentUser,
            ResumeRepository resumeRepository,
            ProfileSnapshotBuilder profileSnapshotBuilder,
            SkillRepository skillRepository,
            ProjectRepository projectRepository,
            BulkJobAnalysisService bulkJobAnalysisService,
            OpenRouterClient openRouterClient,
            OpenRouterProperties openRouterProperties,
            RoadmapPromptV1 promptTemplate,
            RoadmapValidator extractionValidator,
            ObjectMapper objectMapper) {
        this.roadmapRepository = roadmapRepository;
        this.roadmapTaskRepository = roadmapTaskRepository;
        this.profileService = profileService;
        this.currentUser = currentUser;
        this.resumeRepository = resumeRepository;
        this.profileSnapshotBuilder = profileSnapshotBuilder;
        this.skillRepository = skillRepository;
        this.projectRepository = projectRepository;
        this.bulkJobAnalysisService = bulkJobAnalysisService;
        this.openRouterClient = openRouterClient;
        this.openRouterProperties = openRouterProperties;
        this.promptTemplate = promptTemplate;
        this.extractionValidator = extractionValidator;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public RoadmapResponse generate(List<Long> jobPostingIds, boolean force) {
        UserProfile profile = profileService.getOrCreateProfile();
        String targetRole = profile.getTargetPosition();
        if (targetRole == null || targetRole.isBlank()) {
            throw new BadRequestException("Set a target position in your profile before generating a roadmap.");
        }

        List<Long> sourceIds = jobPostingIds == null
                ? List.of()
                : jobPostingIds.stream().distinct().sorted().toList();

        String model = openRouterProperties.getModel();
        String promptVersion = promptTemplate.version();
        String profileSnapshot = profileSnapshotBuilder.build(findMasterResumeOrNull(profile.getId()));
        String profileVersionHash = sha256(profileSnapshot);
        String demandSummary = buildDemandSummary(sourceIds);
        String cacheKey = buildCacheKey(targetRole, model, promptVersion, profileVersionHash, sourceIds, demandSummary);

        if (!force) {
            Optional<Roadmap> cached = roadmapRepository.findByCacheKeyAndStatus(cacheKey, AnalysisStatus.SUCCESS);
            if (cached.isPresent()) {
                return toResponse(cached.get());
            }
        }

        AiCompletionRequest aiRequest = new AiCompletionRequest(
                "career-roadmap",
                promptTemplate.id(),
                promptVersion,
                promptTemplate.renderSystemPrompt(),
                promptTemplate.renderUserPrompt(Map.of(
                        "targetRole", targetRole,
                        "profileSummary", profileSnapshot,
                        "demandSummary", demandSummary)));

        AiCompletionResult completion;
        try {
            completion = openRouterClient.complete(aiRequest);
        } catch (AiException ex) {
            persistFailure(profile, targetRole, model, promptVersion, cacheKey, profileVersionHash, sourceIds, ex.getMessage());
            throw ex;
        }

        RoadmapExtractionResult validated;
        try {
            validated = extractionValidator.parseAndValidate(completion.content());
        } catch (AiException ex) {
            persistFailure(profile, targetRole, completion.modelUsed(), promptVersion, cacheKey, profileVersionHash, sourceIds, ex.getMessage());
            throw ex;
        }

        List<Skill> skills = skillRepository.findByUserProfileIdOrderByNameAsc(profile.getId());
        List<Project> projects = projectRepository.findByUserProfileIdOrderByNameAsc(profile.getId());

        List<MonthContentResponse> monthContents = validated.months().stream().map(this::toMonthContent).toList();

        // Yalnızca SUCCESS satırları önbellek anahtarıyla eşsizdir (bkz. V6 migration) — force=true
        // ile yeniden çalıştırılan bir üretim varsa önceki SUCCESS satırı silinip yeniden
        // eklenmez, yerinde güncellenir (bkz. JobAnalysisService, aynı desen). Alt RoadmapTask
        // satırları (varsa, aynı cache key'e sahip bir önceki üretimden kalan) önce silinir —
        // Requirement'larla aynı "delete önce, sonra insert" sırası (CHALLENGES.md #19'u tekrar
        // etmemek için).
        Roadmap roadmap = roadmapRepository
                .findByCacheKeyAndStatus(cacheKey, AnalysisStatus.SUCCESS)
                .orElseGet(Roadmap::new);
        if (roadmap.getId() != null) {
            roadmapTaskRepository.deleteByRoadmapId(roadmap.getId());
        }
        roadmap.setUserProfile(profile);
        roadmap.setTargetRole(targetRole);
        roadmap.setHorizonMonths(HORIZON_MONTHS);
        roadmap.setGeneratedAt(java.time.Instant.now());
        roadmap.setModelUsed(completion.modelUsed());
        roadmap.setPromptVersion(promptVersion);
        roadmap.setProfileVersionHash(profileVersionHash);
        roadmap.setStatus(AnalysisStatus.SUCCESS);
        roadmap.setErrorMessage(null);
        roadmap.setInputTokens(completion.inputTokens());
        roadmap.setOutputTokens(completion.outputTokens());
        roadmap.setCacheKey(cacheKey);
        roadmap.setOutdated(false);
        roadmap.setSourceJobPostingIds(joinIds(sourceIds));
        roadmap.setContent(writeJson(monthContents));
        roadmap = roadmapRepository.save(roadmap);

        List<RoadmapTask> tasks = buildTasks(roadmap, validated.months(), skills, projects);
        roadmapTaskRepository.saveAll(tasks);

        return toResponse(roadmap, sourceIds, monthContents, tasks.stream().map(PracticalTaskResponse::from).toList());
    }

    @Transactional
    public RoadmapResponse getLatest() {
        UserProfile profile = profileService.getOrCreateProfile();
        Roadmap latest = roadmapRepository
                .findFirstByUserProfileIdAndStatusOrderByCreatedAtDesc(profile.getId(), AnalysisStatus.SUCCESS)
                .orElseThrow(() -> new ResourceNotFoundException("No roadmap generated yet"));
        refreshOutdatedFlag(profile, latest);
        return toResponse(latest);
    }

    @Transactional
    public RoadmapResponse updateTaskStatus(Long taskId, RoadmapTaskStatus status) {
        UserProfile profile = profileService.getOrCreateProfile();
        RoadmapTask task = roadmapTaskRepository.findById(taskId)
                .filter(t -> t.getRoadmap().getUserProfile().getId().equals(profile.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Roadmap task not found: " + taskId));
        task.setStatus(status);
        roadmapTaskRepository.save(task);
        return toResponse(task.getRoadmap());
    }

    private void refreshOutdatedFlag(UserProfile profile, Roadmap latest) {
        if (latest.isOutdated()) {
            return;
        }
        List<Long> sourceIds = parseIds(latest.getSourceJobPostingIds());
        String profileSnapshot = profileSnapshotBuilder.build(findMasterResumeOrNull(profile.getId()));
        String profileVersionHash = sha256(profileSnapshot);
        String demandSummary = buildDemandSummary(sourceIds);
        String currentCacheKey = buildCacheKey(
                latest.getTargetRole(), openRouterProperties.getModel(), promptTemplate.version(),
                profileVersionHash, sourceIds, demandSummary);
        if (!currentCacheKey.equals(latest.getCacheKey())) {
            latest.setOutdated(true);
            roadmapRepository.save(latest);
        }
    }

    private String buildDemandSummary(List<Long> jobPostingIds) {
        if (jobPostingIds.isEmpty()) {
            return "";
        }
        BulkJobAnalysisResponse bulk = bulkJobAnalysisService.analyze(jobPostingIds);
        List<TechnologyFrequency> source = !bulk.topSkillGaps().isEmpty() ? bulk.topSkillGaps() : bulk.technologyFrequency();
        if (source.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Selected ").append(bulk.selectedCount()).append(" job posting(s), ")
                .append(bulk.analyzedCount()).append(" already analyzed.\n");
        for (TechnologyFrequency tech : source.stream().limit(MAX_DEMAND_ITEMS_IN_PROMPT).toList()) {
            sb.append("- ").append(tech.name()).append(": required in ").append(tech.occurrenceCount())
                    .append(" posting(s); your match — met=").append(tech.metCount())
                    .append(" partial=").append(tech.partialCount())
                    .append(" missing=").append(tech.missingCount())
                    .append(" unverified=").append(tech.unverifiedCount())
                    .append('\n');
        }
        return sb.toString();
    }

    private MonthContentResponse toMonthContent(RawMonthlyPlanItem month) {
        return new MonthContentResponse(
                month.monthIndex(),
                month.objective(),
                month.prioritySkills(),
                month.technicalSubtopics(),
                month.suggestedPortfolioProjects(),
                month.completionCriteria(),
                month.skillGapRationale());
    }

    private List<RoadmapTask> buildTasks(Roadmap roadmap, List<RawMonthlyPlanItem> months, List<Skill> skills, List<Project> projects) {
        return months.stream()
                .flatMap(month -> month.practicalTasks().stream().map(task -> toTask(roadmap, month.monthIndex(), task, skills, projects)))
                .toList();
    }

    private RoadmapTask toTask(Roadmap roadmap, int monthIndex, RawPracticalTaskItem raw, List<Skill> skills, List<Project> projects) {
        RoadmapTask task = new RoadmapTask();
        task.setRoadmap(roadmap);
        task.setMonthIndex(monthIndex);
        task.setTopic(raw.description());
        task.setStatus(RoadmapTaskStatus.PENDING);
        task.setLinkedSkill(findExactMatch(skills, Skill::getName, raw.relatedSkillName()));
        task.setLinkedProject(findExactMatch(projects, Project::getName, raw.relatedProjectName()));
        return task;
    }

    private <T> T findExactMatch(List<T> items, java.util.function.Function<T, String> nameExtractor, String target) {
        if (target == null || target.isBlank()) {
            return null;
        }
        return items.stream().filter(item -> nameExtractor.apply(item).equalsIgnoreCase(target.trim())).findFirst().orElse(null);
    }

    private Resume findMasterResumeOrNull(Long profileId) {
        return resumeRepository.findByUserProfileIdAndTypeOrderByVersionDesc(profileId, ResumeType.MASTER).stream()
                .findFirst()
                .orElse(null);
    }

    private void persistFailure(
            UserProfile profile, String targetRole, String model, String promptVersion, String cacheKey,
            String profileVersionHash, List<Long> sourceIds, String errorMessage) {
        Roadmap failed = new Roadmap();
        failed.setUserProfile(profile);
        failed.setTargetRole(targetRole);
        failed.setHorizonMonths(HORIZON_MONTHS);
        failed.setGeneratedAt(java.time.Instant.now());
        failed.setModelUsed(model == null || model.isBlank() ? "unconfigured" : model);
        failed.setPromptVersion(promptVersion);
        failed.setProfileVersionHash(profileVersionHash);
        failed.setStatus(AnalysisStatus.FAILED);
        failed.setErrorMessage(errorMessage);
        failed.setCacheKey(cacheKey);
        failed.setSourceJobPostingIds(joinIds(sourceIds));
        roadmapRepository.save(failed);
    }

    private RoadmapResponse toResponse(Roadmap roadmap) {
        List<Long> sourceIds = parseIds(roadmap.getSourceJobPostingIds());
        List<MonthContentResponse> monthContents = readJson(roadmap.getContent());
        List<PracticalTaskResponse> tasks = roadmapTaskRepository.findByRoadmapIdOrderByMonthIndexAscIdAsc(roadmap.getId())
                .stream().map(PracticalTaskResponse::from).toList();
        return toResponse(roadmap, sourceIds, monthContents, tasks);
    }

    private RoadmapResponse toResponse(
            Roadmap roadmap, List<Long> sourceIds, List<MonthContentResponse> monthContents, List<PracticalTaskResponse> tasks) {
        List<MonthlyPlanResponse> months = monthContents.stream()
                .map(content -> MonthlyPlanResponse.from(
                        content, tasks.stream().filter(t -> t.monthIndex() == content.monthIndex()).toList()))
                .toList();
        return RoadmapResponse.from(roadmap, sourceIds, months);
    }

    private String buildCacheKey(
            String targetRole, String model, String promptVersion, String profileVersionHash,
            List<Long> sourceIds, String demandSummary) {
        return sha256(currentUser.id() + "|" + targetRole + "|" + model + "|" + promptVersion + "|" + profileVersionHash + "|"
                + HORIZON_MONTHS + "|" + joinIds(sourceIds) + "|" + sha256(demandSummary));
    }

    private String joinIds(List<Long> ids) {
        return ids.isEmpty() ? "none" : ids.stream().map(String::valueOf).reduce((a, b) -> a + "," + b).orElse("none");
    }

    private List<Long> parseIds(String joined) {
        if (joined == null || joined.isBlank() || joined.equals("none")) {
            return List.of();
        }
        return java.util.Arrays.stream(joined.split(",")).map(Long::parseLong).toList();
    }

    private String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available on this JVM", ex);
        }
    }

    private String writeJson(List<MonthContentResponse> months) {
        try {
            return objectMapper.writeValueAsString(months);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not serialize validated roadmap content", ex);
        }
    }

    private List<MonthContentResponse> readJson(String json) {
        try {
            CollectionType listType = objectMapper.getTypeFactory().constructCollectionType(List.class, MonthContentResponse.class);
            return objectMapper.readValue(json, listType);
        } catch (Exception ex) {
            throw new IllegalStateException("Stored roadmap content is not valid JSON", ex);
        }
    }
}
