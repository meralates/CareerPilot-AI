package com.careerpilot.roadmap;

import com.careerpilot.ai.AiException;
import com.careerpilot.ai.OpenRouterClient;
import com.careerpilot.ai.OpenRouterProperties;
import com.careerpilot.ai.dto.AiCompletionRequest;
import com.careerpilot.ai.dto.AiCompletionResult;
import com.careerpilot.ai.prompt.RoadmapPromptV2;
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
import com.careerpilot.roadmap.dto.RoadmapParamsRequest;
import com.careerpilot.roadmap.dto.RoadmapResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI Career Roadmap üretimi (FR-07, Sprint 6'da genişletildi). Kullanıcı süre, haftalık saat, yetkinlik
 * seçimi ve hedefleri belirler; AI yalnızca içerik üretir. İlerleme yüzdesi her zaman gerçek görev
 * satırlarından backend'de hesaplanır ({@link RoadmapMapper}). Yetkinlik seviyeleri bu akışta HİÇBİR ZAMAN
 * otomatik değiştirilmez. Yeniden üretim ({@link #regenerate}) yalnızca dokunulmamış, bekleyen AI
 * görevlerini değiştirir; düzenlenmiş/manuel/tamamlanmış görevler korunur.
 *
 * <p>Önbellek/outdated deseni önceki sprintlerle aynıdır (bkz. V6/V10): yalnızca SUCCESS satırlar cache key
 * üzerinde eşsizdir; aynı girdilerle ikinci çağrı AI'yı çağırmadan mevcut roadmap'i döner.
 */
@Service
public class RoadmapService {

    private static final int LEGACY_HORIZON_MONTHS = 6;
    private static final int MAX_DEMAND_ITEMS_IN_PROMPT = 10;
    private static final int MAX_TOPICS_PER_MONTH = 5;

    private final RoadmapRepository roadmapRepository;
    private final RoadmapTaskRepository roadmapTaskRepository;
    private final RoadmapTopicRepository roadmapTopicRepository;
    private final RoadmapSkillTargetRepository skillTargetRepository;
    private final RoadmapMapper mapper;
    private final ProfileService profileService;
    private final com.careerpilot.common.CurrentUser currentUser;
    private final ResumeRepository resumeRepository;
    private final ProfileSnapshotBuilder profileSnapshotBuilder;
    private final SkillRepository skillRepository;
    private final ProjectRepository projectRepository;
    private final BulkJobAnalysisService bulkJobAnalysisService;
    private final OpenRouterClient openRouterClient;
    private final OpenRouterProperties openRouterProperties;
    private final RoadmapPromptV2 promptTemplate;
    private final RoadmapValidator extractionValidator;

    private final com.careerpilot.common.AiPreferences preferences;

    public RoadmapService(
            RoadmapRepository roadmapRepository,
            RoadmapTaskRepository roadmapTaskRepository,
            RoadmapTopicRepository roadmapTopicRepository,
            RoadmapSkillTargetRepository skillTargetRepository,
            RoadmapMapper mapper,
            ProfileService profileService,
            com.careerpilot.common.CurrentUser currentUser,
            ResumeRepository resumeRepository,
            ProfileSnapshotBuilder profileSnapshotBuilder,
            SkillRepository skillRepository,
            ProjectRepository projectRepository,
            BulkJobAnalysisService bulkJobAnalysisService,
            OpenRouterClient openRouterClient,
            OpenRouterProperties openRouterProperties,
            RoadmapPromptV2 promptTemplate,
            RoadmapValidator extractionValidator,
            com.careerpilot.common.AiPreferences preferences) {
        this.preferences = preferences;
        this.roadmapRepository = roadmapRepository;
        this.roadmapTaskRepository = roadmapTaskRepository;
        this.roadmapTopicRepository = roadmapTopicRepository;
        this.skillTargetRepository = skillTargetRepository;
        this.mapper = mapper;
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
    }

    /** Sprint 3D uyumlu uç nokta: hedef pozisyon profilden, süre 6 ay, yetkinlik seçimi yok. */
    @Transactional
    public RoadmapResponse generateDefault(List<Long> jobPostingIds, boolean force) {
        UserProfile profile = profileService.getOrCreateProfile();
        String targetRole = profile.getTargetPosition();
        if (targetRole == null || targetRole.isBlank()) {
            throw new BadRequestException("Set a target position in your profile before generating a roadmap.");
        }
        GenParams params = new GenParams("AI career roadmap: " + targetRole, targetRole, LEGACY_HORIZON_MONTHS,
                null, null, List.of(), null, distinctSorted(jobPostingIds));
        return run(profile, params, null, force, true);
    }

    /** Yeni bir AI roadmap oluşturur (geçmiş korunur; aynı girdi = aynı kayıt, AI çağrısı yok). */
    @Transactional
    public RoadmapResponse generate(RoadmapParamsRequest request, boolean force) {
        UserProfile profile = profileService.getOrCreateProfile();
        List<ResolvedSkill> skills = resolveSkills(profile, request);
        if (skills.isEmpty() && (request.personalObjectives() == null || request.personalObjectives().isBlank())
                && request.jobPostingIdsOrEmpty().isEmpty()) {
            throw new BadRequestException(
                    "Select at least one skill to develop (or add personal objectives / job analysis context).");
        }
        GenParams params = new GenParams(request.title().trim(), request.targetRole().trim(), request.durationMonths(),
                request.weeklyStudyHours(), request.startDate(), skills, blankToNull(request.personalObjectives()),
                distinctSorted(request.jobPostingIdsOrEmpty()));
        return run(profile, params, null, force, false);
    }

    /**
     * Mevcut bir roadmap'i yeniden üretir. Açık onay şarttır; yalnızca dokunulmamış, bekleyen AI görevleri
     * ve görevsiz kalan AI konuları değiştirilir. Düzenlenmiş, manuel ve tamamlanmış görevler korunur.
     */
    @Transactional
    public RoadmapResponse regenerate(Long roadmapId, boolean confirmReplaceUntouched) {
        if (!confirmReplaceUntouched) {
            throw new BadRequestException(
                    "Regeneration replaces untouched pending AI tasks. Confirm to proceed; your edited, manual and "
                            + "completed tasks are always kept.");
        }
        UserProfile profile = profileService.getOrCreateProfile();
        Roadmap roadmap = roadmapRepository.findByIdAndUserProfileIdAndStatus(roadmapId, profile.getId(), AnalysisStatus.SUCCESS)
                .orElseThrow(() -> new ResourceNotFoundException("Roadmap not found: " + roadmapId));
        if (roadmap.getOrigin() == RoadmapOrigin.MANUAL) {
            // Manuel plan: AI içeriği yok; aynı yöntemle "AI ile doldurma" olarak üretilir, manuel görevler korunur.
            roadmap.setOrigin(RoadmapOrigin.AI);
        }
        List<ResolvedSkill> skills = skillTargetRepository.findByRoadmapIdOrderByIdAsc(roadmap.getId()).stream()
                .map(t -> new ResolvedSkill(t.getSkill(), t.getSkillName(), t.getDesiredLevel()))
                .toList();
        GenParams params = new GenParams(roadmap.getTitle(), roadmap.getTargetRole(), roadmap.getHorizonMonths(),
                roadmap.getWeeklyStudyHours(), roadmap.getStartDate(), skills, roadmap.getPersonalObjectives(),
                mapper.parseIds(roadmap.getSourceJobPostingIds()));
        return run(profile, params, roadmap, true, false);
    }

    @Transactional
    public RoadmapResponse getLatest() {
        UserProfile profile = profileService.getOrCreateProfile();
        Roadmap latest = roadmapRepository
                .findFirstByUserProfileIdAndStatusOrderByCreatedAtDesc(profile.getId(), AnalysisStatus.SUCCESS)
                .orElseThrow(() -> new ResourceNotFoundException("No roadmap generated yet"));
        refreshOutdatedFlag(profile, latest);
        return mapper.toResponse(latest);
    }

    /** Detay görünümü: AI roadmap'te outdated bayrağı tazelenir (AI çağrısı yok). */
    @Transactional
    public void refreshOutdated(Roadmap roadmap) {
        if (roadmap.getOrigin() == RoadmapOrigin.AI) {
            refreshOutdatedFlag(profileService.getOrCreateProfile(), roadmap);
        }
    }

    @Transactional
    public RoadmapResponse updateTaskStatus(Long taskId, RoadmapTaskStatus status) {
        UserProfile profile = profileService.getOrCreateProfile();
        RoadmapTask task = roadmapTaskRepository.findOwned(taskId, profile.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Roadmap task not found: " + taskId));
        task.setStatus(status);
        task.setCompletedAt(status == RoadmapTaskStatus.DONE ? Instant.now() : null);
        roadmapTaskRepository.save(task);
        return mapper.toResponse(task.getRoadmap());
    }

    // ------------------------------------------------------------------ generation core

    private RoadmapResponse run(UserProfile profile, GenParams p, Roadmap target, boolean force, boolean legacy) {
        List<Long> sourceIds = p.jobIds();
        String model = openRouterProperties.getModel();
        String promptVersion = promptTemplate.version();
        String profileSnapshot = profileSnapshotBuilder.build(findMasterResumeOrNull(profile.getId()));
        String profileVersionHash = sha256(profileSnapshot);
        String demandSummary = buildDemandSummary(sourceIds);
        String cacheKey = languageKey(
                buildCacheKey(p, model, promptVersion, profileVersionHash, demandSummary), preferences.language());

        Roadmap roadmap = target;
        if (roadmap == null) {
            Optional<Roadmap> cached = roadmapRepository.findByCacheKeyAndStatus(cacheKey, AnalysisStatus.SUCCESS);
            if (cached.isPresent() && !force) {
                return mapper.toResponse(cached.get());
            }
            roadmap = cached.orElse(null);
        }

        AiCompletionRequest aiRequest = new AiCompletionRequest(
                "career-roadmap", promptTemplate.id(), promptVersion,
                com.careerpilot.ai.prompt.LanguageDirective.apply(promptTemplate.renderSystemPrompt(), preferences.language()),
                promptTemplate.renderUserPrompt(Map.of(
                        "targetRole", p.targetRole(),
                        "durationMonths", String.valueOf(p.months()),
                        "weeklyHours", p.weeklyHours() == null ? "not specified" : String.valueOf(p.weeklyHours()),
                        "startDate", p.startDate() == null ? "not specified" : p.startDate().toString(),
                        "selectedSkills", describeSkills(p.skills()),
                        "objectives", p.objectives() == null ? "" : p.objectives(),
                        "profileSummary", profileSnapshot,
                        "demandSummary", demandSummary)));

        boolean persistFailureRow = roadmap == null;
        AiCompletionResult completion;
        try {
            completion = openRouterClient.complete(aiRequest);
        } catch (AiException ex) {
            if (persistFailureRow) {
                persistFailure(profile, p, model, promptVersion, cacheKey, profileVersionHash, ex.getMessage());
            }
            throw ex;
        }

        RoadmapExtractionResult validated;
        try {
            validated = extractionValidator.parseAndValidate(completion.content(), p.months());
        } catch (AiException ex) {
            if (persistFailureRow) {
                persistFailure(profile, p, completion.modelUsed(), promptVersion, cacheKey, profileVersionHash, ex.getMessage());
            }
            throw ex;
        }

        boolean isNew = roadmap == null;
        if (isNew) {
            roadmap = new Roadmap();
            roadmap.setOrigin(RoadmapOrigin.AI);
            roadmap.setLifecycle(RoadmapLifecycle.ACTIVE);
        } else {
            // Yalnızca dokunulmamış, bekleyen AI görevleri ve görevsiz kalan AI konuları değiştirilir (CHALLENGES #19 sırası: önce sil).
            roadmapTaskRepository.deleteAll(roadmapTaskRepository.findReplaceable(roadmap.getId()));
            roadmapTaskRepository.flush();
            for (RoadmapTopic topic : roadmapTopicRepository.findByRoadmapIdAndOrigin(roadmap.getId(), RoadmapOrigin.AI)) {
                if (roadmapTopicRepository.countTasks(topic.getId()) == 0) {
                    roadmapTopicRepository.delete(topic);
                }
            }
            roadmapTopicRepository.flush();
        }
        if (isNew || legacy) {
            roadmap.setTitle(p.title());
        }
        roadmap.setUserProfile(profile);
        roadmap.setTargetRole(p.targetRole());
        roadmap.setHorizonMonths(p.months());
        roadmap.setWeeklyStudyHours(p.weeklyHours());
        roadmap.setStartDate(p.startDate());
        roadmap.setPersonalObjectives(p.objectives());
        roadmap.setGeneratedAt(Instant.now());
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
        roadmap.setContent(mapper.writeContent(validated.months().stream().map(this::toMonthContent).toList()));
        roadmap = roadmapRepository.save(roadmap);

        if (isNew && !p.skills().isEmpty()) {
            for (ResolvedSkill skill : p.skills()) {
                RoadmapSkillTarget target1 = new RoadmapSkillTarget();
                target1.setRoadmap(roadmap);
                target1.setSkill(skill.skill());
                target1.setSkillName(skill.name());
                target1.setDesiredLevel(skill.desiredLevel());
                skillTargetRepository.save(target1);
            }
        }

        List<Skill> skills = skillRepository.findByUserProfileIdOrderByNameAsc(profile.getId());
        List<Project> projects = projectRepository.findByUserProfileIdOrderByNameAsc(profile.getId());
        for (RawMonthlyPlanItem month : validated.months()) {
            Map<String, RoadmapTopic> topicsBySkill = new LinkedHashMap<>();
            for (String skillName : month.prioritySkills().stream().limit(MAX_TOPICS_PER_MONTH).toList()) {
                RoadmapTopic topic = new RoadmapTopic();
                topic.setRoadmap(roadmap);
                topic.setMonthIndex(month.monthIndex());
                topic.setTitle(truncate(skillName, 200));
                topic.setPriority(TaskPriority.HIGH);
                topic.setOrigin(RoadmapOrigin.AI);
                topicsBySkill.put(skillName.trim().toLowerCase(Locale.ROOT), roadmapTopicRepository.save(topic));
            }
            int index = 0;
            for (RawPracticalTaskItem raw : month.practicalTasks()) {
                RoadmapTask task = toTask(roadmap, month.monthIndex(), raw, index++, skills, projects, topicsBySkill);
                roadmapTaskRepository.save(task);
            }
        }
        return mapper.toResponse(roadmap);
    }

    private RoadmapTask toTask(Roadmap roadmap, int monthIndex, RawPracticalTaskItem raw, int indexInMonth,
            List<Skill> skills, List<Project> projects, Map<String, RoadmapTopic> topicsBySkill) {
        RoadmapTask task = new RoadmapTask();
        task.setRoadmap(roadmap);
        task.setMonthIndex(monthIndex);
        task.setTopic(truncate(raw.description(), 300));
        task.setStatus(RoadmapTaskStatus.PENDING);
        task.setOrigin(RoadmapOrigin.AI);
        task.setLinkedSkill(findExactMatch(skills, Skill::getName, raw.relatedSkillName()));
        task.setLinkedProject(findExactMatch(projects, Project::getName, raw.relatedProjectName()));
        if (raw.relatedSkillName() != null) {
            task.setTopicGroup(topicsBySkill.get(raw.relatedSkillName().trim().toLowerCase(Locale.ROOT)));
        }
        int week = raw.weekInMonth() != null && raw.weekInMonth() >= 1 && raw.weekInMonth() <= 4
                ? raw.weekInMonth()
                : (indexInMonth % 4) + 1;
        task.setWeekIndex(week);
        task.setPriority(parsePriority(raw.priority()));
        task.setDueDate(RoadmapDates.dueDate(roadmap.getStartDate(), monthIndex, week));
        return task;
    }

    private TaskPriority parsePriority(String raw) {
        if (raw == null) {
            return TaskPriority.MEDIUM;
        }
        try {
            return TaskPriority.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return TaskPriority.MEDIUM;
        }
    }

    // ------------------------------------------------------------------ helpers

    /** Seçilen yetkinlikleri çözer: skillId verilirse sahiplik doğrulanır (başkasının yetkinliği → 400). */
    List<ResolvedSkill> resolveSkills(UserProfile profile, RoadmapParamsRequest request) {
        List<Skill> inventory = skillRepository.findByUserProfileIdOrderByNameAsc(profile.getId());
        Map<String, ResolvedSkill> byName = new LinkedHashMap<>();
        for (var requested : request.skillsOrEmpty()) {
            Skill skill = null;
            if (requested.skillId() != null) {
                skill = inventory.stream().filter(s -> s.getId().equals(requested.skillId())).findFirst()
                        .orElseThrow(() -> new BadRequestException("Skill not found: " + requested.skillId()));
            } else if (requested.skillName() != null && !requested.skillName().isBlank()) {
                skill = findExactMatch(inventory, Skill::getName, requested.skillName());
            } else {
                throw new BadRequestException("Each selected skill needs a skillId or a skillName.");
            }
            String name = skill != null ? skill.getName() : requested.skillName().trim();
            Short desired = requested.desiredLevel() != null ? requested.desiredLevel()
                    : (skill != null && skill.getTargetLevel() >= 1 ? skill.getTargetLevel() : null);
            byName.putIfAbsent(name.toLowerCase(Locale.ROOT), new ResolvedSkill(skill, name, desired));
        }
        return new ArrayList<>(byName.values());
    }

    private String describeSkills(List<ResolvedSkill> skills) {
        StringBuilder sb = new StringBuilder();
        for (ResolvedSkill s : skills) {
            sb.append("- ").append(s.name()).append(": ");
            sb.append(s.skill() != null ? "current level " + s.skill().getCurrentLevel() + "/5" : "not in the candidate's skill inventory");
            if (s.desiredLevel() != null) {
                sb.append(", desired level ").append(s.desiredLevel()).append("/5");
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    private void refreshOutdatedFlag(UserProfile profile, Roadmap latest) {
        if (latest.isOutdated() || latest.getOrigin() != RoadmapOrigin.AI) {
            return;
        }
        List<Long> sourceIds = mapper.parseIds(latest.getSourceJobPostingIds());
        String profileVersionHash = sha256(profileSnapshotBuilder.build(findMasterResumeOrNull(profile.getId())));
        List<ResolvedSkill> skills = skillTargetRepository.findByRoadmapIdOrderByIdAsc(latest.getId()).stream()
                .map(t -> new ResolvedSkill(t.getSkill(), t.getSkillName(), t.getDesiredLevel())).toList();
        GenParams p = new GenParams(latest.getTitle(), latest.getTargetRole(), latest.getHorizonMonths(),
                latest.getWeeklyStudyHours(), latest.getStartDate(), skills, latest.getPersonalObjectives(), sourceIds);
        String currentCacheKey = buildCacheKey(p, openRouterProperties.getModel(), promptTemplate.version(),
                profileVersionHash, buildDemandSummary(sourceIds));
        if (java.util.Arrays.stream(com.careerpilot.common.AnalysisLanguage.values())
                .noneMatch(l -> languageKey(currentCacheKey, l).equals(latest.getCacheKey()))) {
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
        return new MonthContentResponse(month.monthIndex(), month.objective(), month.prioritySkills(),
                month.technicalSubtopics(), month.suggestedPortfolioProjects(), month.completionCriteria(),
                month.skillGapRationale());
    }

    private <T> T findExactMatch(List<T> items, Function<T, String> nameExtractor, String target) {
        if (target == null || target.isBlank()) {
            return null;
        }
        return items.stream().filter(item -> nameExtractor.apply(item).equalsIgnoreCase(target.trim())).findFirst().orElse(null);
    }

    private Resume findMasterResumeOrNull(Long profileId) {
        return resumeRepository.findByUserProfileIdAndTypeOrderByVersionDesc(profileId, ResumeType.MASTER).stream()
                .findFirst().orElse(null);
    }

    private void persistFailure(UserProfile profile, GenParams p, String model, String promptVersion, String cacheKey,
            String profileVersionHash, String errorMessage) {
        Roadmap failed = new Roadmap();
        failed.setUserProfile(profile);
        failed.setTitle(p.title());
        failed.setTargetRole(p.targetRole());
        failed.setHorizonMonths(p.months());
        failed.setGeneratedAt(Instant.now());
        failed.setModelUsed(model == null || model.isBlank() ? "unconfigured" : model);
        failed.setPromptVersion(promptVersion);
        failed.setProfileVersionHash(profileVersionHash);
        failed.setStatus(AnalysisStatus.FAILED);
        failed.setErrorMessage(errorMessage);
        failed.setCacheKey(cacheKey);
        failed.setSourceJobPostingIds(joinIds(p.jobIds()));
        roadmapRepository.save(failed);
    }

    private String buildCacheKey(GenParams p, String model, String promptVersion, String profileVersionHash, String demandSummary) {
        String skills = p.skills().stream()
                .map(s -> s.name().toLowerCase(Locale.ROOT) + ":" + s.desiredLevel())
                .sorted().reduce((a, b) -> a + "," + b).orElse("none");
        return sha256(currentUser.id() + "|" + p.targetRole() + "|" + model + "|" + promptVersion + "|" + profileVersionHash + "|"
                + p.months() + "|" + joinIds(p.jobIds()) + "|" + sha256(demandSummary) + "|" + p.title() + "|"
                + p.weeklyHours() + "|" + p.startDate() + "|" + skills + "|" + sha256(String.valueOf(p.objectives())));
    }

    private List<Long> distinctSorted(List<Long> ids) {
        return ids == null ? List.of() : ids.stream().distinct().sorted().toList();
    }

    private String joinIds(List<Long> ids) {
        return ids.isEmpty() ? "none" : ids.stream().map(String::valueOf).reduce((a, b) -> a + "," + b).orElse("none");
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String truncate(String value, int max) {
        String trimmed = value.trim();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }

    /** İngilizce anahtar eski biçimle aynıdır. */
    private String languageKey(String key, com.careerpilot.common.AnalysisLanguage language) {
        return language.cacheSuffix().isEmpty() ? key : sha256(key + language.cacheSuffix());
    }

    private String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available on this JVM", ex);
        }
    }

    record GenParams(String title, String targetRole, int months, Integer weeklyHours, LocalDate startDate,
            List<ResolvedSkill> skills, String objectives, List<Long> jobIds) {
    }

    record ResolvedSkill(Skill skill, String name, Short desiredLevel) {
    }
}
