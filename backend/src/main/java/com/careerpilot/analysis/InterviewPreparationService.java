package com.careerpilot.analysis;

import com.careerpilot.ai.AiException;
import com.careerpilot.ai.OpenRouterClient;
import com.careerpilot.ai.OpenRouterProperties;
import com.careerpilot.ai.PiiRedactor;
import com.careerpilot.ai.dto.AiCompletionRequest;
import com.careerpilot.ai.dto.AiCompletionResult;
import com.careerpilot.ai.prompt.InterviewPreparationPromptV1;
import com.careerpilot.ai.schema.InterviewPreparationExtractionResult;
import com.careerpilot.ai.schema.InterviewPreparationExtractionResult.RawStudyTopicItem;
import com.careerpilot.ai.schema.InterviewPreparationValidator;
import com.careerpilot.analysis.dto.InterviewPreparationResponse;
import com.careerpilot.analysis.dto.StudyTopicResponse;
import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.job.JobPosting;
import com.careerpilot.job.JobPostingRepository;
import com.careerpilot.profile.ProfileService;
import com.careerpilot.profile.Resume;
import com.careerpilot.profile.ResumeRepository;
import com.careerpilot.profile.ResumeType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.type.CollectionType;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI Interview Preparation'ın tek giriş noktası (FR-10). Çıktı; soru bankası, cevap puanlama
 * veya canlı mülakat simülasyonu DEĞİL, konu bazlı bir çalışma rehberidir. Mevcut bir Job Analysis
 * varsa, onun MISSING/PARTIAL gereksinimleri "bilinen boşluklar" olarak AI'ye bağlam sağlar —
 * zorunlu değildir, analiz yoksa ilan metni + profil özeti tek başına yeterlidir.
 *
 * <p>Önbellek/outdated/force-reanalysis deseni {@code JobAnalysisService}/{@code
 * CvOptimizationService} ile birebir aynıdır (bkz. V5 migration).
 */
@Service
public class InterviewPreparationService {

    private final JobPostingRepository jobPostingRepository;
    private final PreparationRepository preparationRepository;
    private final RequirementRepository requirementRepository;
    private final JobAnalysisRepository jobAnalysisRepository;
    private final ResumeRepository resumeRepository;
    private final ProfileService profileService;
    private final com.careerpilot.common.CurrentUser currentUser;
    private final ProfileSnapshotBuilder profileSnapshotBuilder;
    private final OpenRouterClient openRouterClient;
    private final OpenRouterProperties openRouterProperties;
    private final InterviewPreparationPromptV1 promptTemplate;
    private final InterviewPreparationValidator extractionValidator;
    private final ObjectMapper objectMapper;
    private final com.careerpilot.common.AiPreferences preferences;

    public InterviewPreparationService(
            JobPostingRepository jobPostingRepository,
            PreparationRepository preparationRepository,
            RequirementRepository requirementRepository,
            JobAnalysisRepository jobAnalysisRepository,
            ResumeRepository resumeRepository,
            ProfileService profileService,
            com.careerpilot.common.CurrentUser currentUser,
            ProfileSnapshotBuilder profileSnapshotBuilder,
            OpenRouterClient openRouterClient,
            OpenRouterProperties openRouterProperties,
            InterviewPreparationPromptV1 promptTemplate,
            InterviewPreparationValidator extractionValidator,
            ObjectMapper objectMapper,
            com.careerpilot.common.AiPreferences preferences) {
        this.preferences = preferences;
        this.jobPostingRepository = jobPostingRepository;
        this.preparationRepository = preparationRepository;
        this.requirementRepository = requirementRepository;
        this.jobAnalysisRepository = jobAnalysisRepository;
        this.resumeRepository = resumeRepository;
        this.profileService = profileService;
        this.currentUser = currentUser;
        this.profileSnapshotBuilder = profileSnapshotBuilder;
        this.openRouterClient = openRouterClient;
        this.openRouterProperties = openRouterProperties;
        this.promptTemplate = promptTemplate;
        this.extractionValidator = extractionValidator;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public InterviewPreparationResponse analyze(Long jobPostingId, boolean force) {
        JobPosting jobPosting = findJobPosting(jobPostingId);
        Resume masterResume = findMasterResumeOrNull();

        String model = openRouterProperties.getModel();
        String promptVersion = promptTemplate.version();
        String profileSnapshot = profileSnapshotBuilder.build(masterResume);
        String profileVersionHash = sha256(profileSnapshot);
        JobAnalysis latestAnalysis = findLatestAnalysisOrNull(jobPostingId);
        String gapsSummary = buildGapsSummary(latestAnalysis);
        String cacheKey = languageKey(
                buildCacheKey(jobPosting, model, promptVersion, profileVersionHash, latestAnalysis), preferences.language());

        if (!force) {
            Optional<Preparation> cached = preparationRepository.findByCacheKeyAndStatus(cacheKey, AnalysisStatus.SUCCESS);
            if (cached.isPresent()) {
                return toResponse(cached.get());
            }
        }

        String redactedJobText = PiiRedactor.redact(jobPosting.getFullText());
        AiCompletionRequest aiRequest = new AiCompletionRequest(
                "interview-preparation",
                promptTemplate.id(),
                promptVersion,
                com.careerpilot.ai.prompt.LanguageDirective.apply(promptTemplate.renderSystemPrompt(), preferences.language()),
                promptTemplate.renderUserPrompt(Map.of(
                        "jobPostingText", redactedJobText,
                        "profileSummary", profileSnapshot,
                        "knownGaps", gapsSummary)));

        AiCompletionResult completion;
        try {
            completion = openRouterClient.complete(aiRequest);
        } catch (AiException ex) {
            persistFailure(jobPosting, masterResume, model, promptVersion, cacheKey, profileVersionHash, ex.getMessage());
            throw ex;
        }

        InterviewPreparationExtractionResult validated;
        try {
            validated = extractionValidator.parseAndValidate(completion.content());
        } catch (AiException ex) {
            persistFailure(jobPosting, masterResume, completion.modelUsed(), promptVersion, cacheKey, profileVersionHash, ex.getMessage());
            throw ex;
        }

        List<StudyTopicResponse> topics = validated.topics().stream()
                .map(this::toStudyTopic)
                .filter(Objects::nonNull)
                .toList();

        Preparation preparation = preparationRepository
                .findByCacheKeyAndStatus(cacheKey, AnalysisStatus.SUCCESS)
                .orElseGet(Preparation::new);
        preparation.setJobPosting(jobPosting);
        preparation.setResume(masterResume);
        preparation.setJobAnalysis(latestAnalysis);
        preparation.setType(PreparationType.INTERVIEW_GUIDE);
        preparation.setProfileVersionHash(profileVersionHash);
        preparation.setModelUsed(completion.modelUsed());
        preparation.setPromptVersion(promptVersion);
        preparation.setStatus(AnalysisStatus.SUCCESS);
        preparation.setErrorMessage(null);
        preparation.setInputTokens(completion.inputTokens());
        preparation.setOutputTokens(completion.outputTokens());
        preparation.setCacheKey(cacheKey);
        preparation.setOutdated(false);
        preparation.setContent(writeJson(topics));
        preparation = preparationRepository.save(preparation);

        return InterviewPreparationResponse.from(preparation, topics);
    }

    @Transactional
    public InterviewPreparationResponse getLatest(Long jobPostingId) {
        JobPosting jobPosting = findJobPosting(jobPostingId);
        Preparation latest = preparationRepository
                .findFirstByJobPostingIdAndTypeAndStatusOrderByCreatedAtDesc(
                        jobPostingId, PreparationType.INTERVIEW_GUIDE, AnalysisStatus.SUCCESS)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No interview preparation yet for job posting: " + jobPostingId));

        refreshOutdatedFlag(jobPosting, latest);
        return toResponse(latest);
    }

    private void refreshOutdatedFlag(JobPosting jobPosting, Preparation latest) {
        if (latest.isOutdated()) {
            return;
        }
        String profileSnapshot = profileSnapshotBuilder.build(findMasterResumeOrNull());
        String profileVersionHash = sha256(profileSnapshot);
        JobAnalysis latestAnalysis = findLatestAnalysisOrNull(jobPosting.getId());
        String currentCacheKey = buildCacheKey(
                jobPosting, openRouterProperties.getModel(), promptTemplate.version(), profileVersionHash, latestAnalysis);
        if (java.util.Arrays.stream(com.careerpilot.common.AnalysisLanguage.values())
                .noneMatch(l -> languageKey(currentCacheKey, l).equals(latest.getCacheKey()))) {
            latest.setOutdated(true);
            preparationRepository.save(latest);
        }
    }

    private StudyTopicResponse toStudyTopic(RawStudyTopicItem raw) {
        Priority priority = parsePriority(raw.priority());
        List<String> subtopics = nullToEmpty(raw.subtopics());
        List<String> keyPoints = nullToEmpty(raw.keyPoints());
        List<String> relevantProjects = nullToEmpty(raw.relevantProjects());
        String skillGap = blankToNull(raw.skillGap());
        return new StudyTopicResponse(raw.topic(), subtopics, priority, raw.reason(), keyPoints, relevantProjects, skillGap);
    }

    private Priority parsePriority(String raw) {
        if (raw == null) {
            return Priority.MEDIUM;
        }
        try {
            return Priority.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return Priority.MEDIUM;
        }
    }

    private String buildGapsSummary(JobAnalysis latestAnalysis) {
        if (latestAnalysis == null) {
            return "";
        }
        List<Requirement> requirements = requirementRepository.findByJobAnalysisIdOrderByIdAsc(latestAnalysis.getId());
        StringBuilder sb = new StringBuilder();
        java.util.Set<Requirement> coveredByAlternative = AlternativeGroups.covered(requirements);
        for (Requirement requirement : requirements) {
            if (requirement.getMatchStatus() != RequirementMatchStatus.MISSING
                    && requirement.getMatchStatus() != RequirementMatchStatus.PARTIAL) {
                continue;
            }
            if (coveredByAlternative.contains(requirement)) { // "A OR B": diğer alternatif karşılıyorsa eksiklik değildir
                continue;
            }
            sb.append("- [").append(requirement.getCategory()).append("] ")
                    .append(requirement.getName()).append(": ").append(requirement.getMatchStatus())
                    .append(" (").append(requirement.getImportance()).append(")\n");
        }
        return sb.toString();
    }

    private JobAnalysis findLatestAnalysisOrNull(Long jobPostingId) {
        return jobAnalysisRepository
                .findFirstByJobPostingIdAndStatusOrderByCreatedAtDesc(jobPostingId, AnalysisStatus.SUCCESS)
                .orElse(null);
    }

    private Resume findMasterResumeOrNull() {
        Long profileId = profileService.getOrCreateProfile().getId();
        return resumeRepository.findByUserProfileIdAndTypeOrderByVersionDesc(profileId, ResumeType.MASTER).stream()
                .findFirst()
                .orElse(null);
    }

    private JobPosting findJobPosting(Long jobPostingId) {
        return jobPostingRepository.findByIdAndOwnerId(jobPostingId, currentUser.id())
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found: " + jobPostingId));
    }

    private void persistFailure(
            JobPosting jobPosting, Resume masterResume, String model, String promptVersion,
            String cacheKey, String profileVersionHash, String errorMessage) {
        Preparation failed = new Preparation();
        failed.setJobPosting(jobPosting);
        failed.setResume(masterResume);
        failed.setType(PreparationType.INTERVIEW_GUIDE);
        failed.setProfileVersionHash(profileVersionHash);
        failed.setModelUsed(model == null || model.isBlank() ? "unconfigured" : model);
        failed.setPromptVersion(promptVersion);
        failed.setStatus(AnalysisStatus.FAILED);
        failed.setErrorMessage(errorMessage);
        failed.setCacheKey(cacheKey);
        preparationRepository.save(failed);
    }

    private InterviewPreparationResponse toResponse(Preparation preparation) {
        List<StudyTopicResponse> topics = preparation.getStatus() == AnalysisStatus.SUCCESS
                ? readJson(preparation.getContent())
                : List.of();
        return InterviewPreparationResponse.from(preparation, topics);
    }

    private String buildCacheKey(
            JobPosting jobPosting, String model, String promptVersion, String profileVersionHash, JobAnalysis latestAnalysis) {
        String analysisPart = latestAnalysis != null ? latestAnalysis.getCacheKey() : "no-analysis";
        return sha256(currentUser.id() + "|" + jobPosting.getId() + "|" + model + "|" + promptVersion + "|"
                + sha256(jobPosting.getFullText()) + "|" + profileVersionHash + "|" + analysisPart);
    }

    private List<String> nullToEmpty(List<String> value) {
        return value == null ? List.of() : value;
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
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

    private String writeJson(List<StudyTopicResponse> topics) {
        try {
            return objectMapper.writeValueAsString(topics);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not serialize validated interview preparation topics", ex);
        }
    }

    private List<StudyTopicResponse> readJson(String json) {
        try {
            CollectionType listType = objectMapper.getTypeFactory()
                    .constructCollectionType(List.class, StudyTopicResponse.class);
            return objectMapper.readValue(json, listType);
        } catch (Exception ex) {
            throw new IllegalStateException("Stored interview preparation result is not valid JSON", ex);
        }
    }
}
