package com.careerpilot.analysis;

import com.careerpilot.ai.AiException;
import com.careerpilot.ai.OpenRouterClient;
import com.careerpilot.ai.OpenRouterProperties;
import com.careerpilot.ai.PiiRedactor;
import com.careerpilot.ai.dto.AiCompletionRequest;
import com.careerpilot.ai.dto.AiCompletionResult;
import com.careerpilot.ai.prompt.CvOptimizationPromptV1;
import com.careerpilot.ai.schema.CvOptimizationExtractionResult;
import com.careerpilot.ai.schema.CvOptimizationExtractionResult.RawRecommendationItem;
import com.careerpilot.ai.schema.CvOptimizationValidator;
import com.careerpilot.analysis.dto.CvOptimizationResponse;
import com.careerpilot.analysis.dto.RecommendationResponse;
import com.careerpilot.common.BadRequestException;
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
 * AI CV Optimizer'ın tek giriş noktası (FR-09). AI yalnızca öneri üretir; CV hiçbir zaman otomatik
 * değiştirilmez — kullanıcı önerileri inceleyip kendi CV'sini kendisi düzenler. Kanıtsız/uydurma
 * riskine karşı son savunma burada (backend tarafında) uygulanır: SKILL_TO_HIGHLIGHT/
 * PROJECT_TO_HIGHLIGHT gibi "CV'de olmayan ama öner" kategorileri gerçek bir {@code evidence}
 * taşımadıkça gösterilmez (bkz. {@code JobAnalysisService.toRequirement}, aynı güven modeli).
 *
 * <p>Önbellek/outdated/force-reanalysis deseni {@code JobAnalysisService} ile birebir aynıdır (bkz.
 * V5 migration): yalnızca {@code SUCCESS} satırlar {@code cacheKey} üzerinde eşsizdir.
 */
@Service
public class CvOptimizationService {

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
    private final CvOptimizationPromptV1 promptTemplate;
    private final CvOptimizationValidator extractionValidator;
    private final ObjectMapper objectMapper;
    private final com.careerpilot.common.AiPreferences preferences;

    public CvOptimizationService(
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
            CvOptimizationPromptV1 promptTemplate,
            CvOptimizationValidator extractionValidator,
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
    public CvOptimizationResponse analyze(Long jobPostingId, Long resumeId, boolean force) {
        JobPosting jobPosting = findJobPosting(jobPostingId);
        Resume applicationResume = findOwnedResume(resumeId);
        String cvText = applicationResume.getExtractedText();
        if (cvText == null || cvText.isBlank()) {
            throw new BadRequestException(
                    "Selected resume has no extracted text yet. Add the CV text before running the optimizer.");
        }

        String model = openRouterProperties.getModel();
        String promptVersion = promptTemplate.version();
        String profileSnapshot = profileSnapshotBuilder.build(findMasterResumeOrNull());
        String profileVersionHash = sha256(profileSnapshot);
        JobAnalysis latestAnalysis = findLatestAnalysisOrNull(jobPostingId);
        String gapsSummary = buildGapsSummary(latestAnalysis);
        String cacheKey = languageKey(
                buildCacheKey(jobPosting, applicationResume, model, promptVersion, profileVersionHash, latestAnalysis),
                preferences.language());

        if (!force) {
            Optional<Preparation> cached = preparationRepository.findByCacheKeyAndStatus(cacheKey, AnalysisStatus.SUCCESS);
            if (cached.isPresent()) {
                return toResponse(cached.get());
            }
        }

        String redactedJobText = PiiRedactor.redact(jobPosting.getFullText());
        String redactedCvText = PiiRedactor.redact(cvText);
        AiCompletionRequest aiRequest = new AiCompletionRequest(
                "cv-optimization",
                promptTemplate.id(),
                promptVersion,
                com.careerpilot.ai.prompt.LanguageDirective.apply(promptTemplate.renderSystemPrompt(), preferences.language()),
                promptTemplate.renderUserPrompt(Map.of(
                        "jobPostingText", redactedJobText,
                        "applicationCvText", redactedCvText,
                        "profileSummary", profileSnapshot,
                        "knownGaps", gapsSummary)));

        AiCompletionResult completion;
        try {
            completion = openRouterClient.complete(aiRequest);
        } catch (AiException ex) {
            persistFailure(jobPosting, applicationResume, model, promptVersion, cacheKey, profileVersionHash, ex.getMessage());
            throw ex;
        }

        CvOptimizationExtractionResult validated;
        try {
            validated = extractionValidator.parseAndValidate(completion.content());
        } catch (AiException ex) {
            persistFailure(jobPosting, applicationResume, completion.modelUsed(), promptVersion, cacheKey, profileVersionHash, ex.getMessage());
            throw ex;
        }

        List<RecommendationResponse> recommendations = validated.recommendations().stream()
                .map(this::toRecommendation)
                .filter(Objects::nonNull)
                .toList();

        // Yalnızca SUCCESS satırları önbellek anahtarıyla eşsizdir (bkz. V5 migration) — force=true
        // ile yeniden çalıştırılan bir optimizasyon varsa önceki SUCCESS satırı silinip yeniden
        // eklenmez, yerinde güncellenir (bkz. JobAnalysisService/CvParsingService, aynı desen).
        Preparation preparation = preparationRepository
                .findByCacheKeyAndStatus(cacheKey, AnalysisStatus.SUCCESS)
                .orElseGet(Preparation::new);
        preparation.setJobPosting(jobPosting);
        preparation.setResume(applicationResume);
        preparation.setJobAnalysis(latestAnalysis);
        preparation.setType(PreparationType.CV_SUGGESTION);
        preparation.setProfileVersionHash(profileVersionHash);
        preparation.setModelUsed(completion.modelUsed());
        preparation.setPromptVersion(promptVersion);
        preparation.setStatus(AnalysisStatus.SUCCESS);
        preparation.setErrorMessage(null);
        preparation.setInputTokens(completion.inputTokens());
        preparation.setOutputTokens(completion.outputTokens());
        preparation.setCacheKey(cacheKey);
        preparation.setOutdated(false);
        preparation.setContent(writeJson(recommendations));
        preparation = preparationRepository.save(preparation);

        return CvOptimizationResponse.from(preparation, recommendations);
    }

    @Transactional
    public CvOptimizationResponse getLatest(Long jobPostingId, Long resumeId) {
        JobPosting jobPosting = findJobPosting(jobPostingId);
        Resume resume = findOwnedResume(resumeId);
        Preparation latest = preparationRepository
                .findFirstByJobPostingIdAndResumeIdAndTypeAndStatusOrderByCreatedAtDesc(
                        jobPosting.getId(), resume.getId(), PreparationType.CV_SUGGESTION, AnalysisStatus.SUCCESS)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No CV optimization yet for job posting " + jobPostingId + " and resume " + resumeId));

        refreshOutdatedFlag(jobPosting, resume, latest);
        return toResponse(latest);
    }

    private void refreshOutdatedFlag(JobPosting jobPosting, Resume resume, Preparation latest) {
        if (latest.isOutdated()) {
            return;
        }
        String profileSnapshot = profileSnapshotBuilder.build(findMasterResumeOrNull());
        String profileVersionHash = sha256(profileSnapshot);
        JobAnalysis latestAnalysis = findLatestAnalysisOrNull(jobPosting.getId());
        String currentCacheKey = buildCacheKey(
                jobPosting, resume, openRouterProperties.getModel(), promptTemplate.version(), profileVersionHash, latestAnalysis);
        if (java.util.Arrays.stream(com.careerpilot.common.AnalysisLanguage.values())
                .noneMatch(l -> languageKey(currentCacheKey, l).equals(latest.getCacheKey()))) {
            latest.setOutdated(true);
            preparationRepository.save(latest);
        }
    }

    private RecommendationResponse toRecommendation(RawRecommendationItem raw) {
        RecommendationCategory category = parseCategory(raw.category());
        if (category == null) {
            return null;
        }
        Priority priority = parsePriority(raw.priority());
        String currentPhrasing = blankToNull(raw.currentPhrasing());
        String evidence = blankToNull(raw.evidence());

        // SKILL_TO_HIGHLIGHT/PROJECT_TO_HIGHLIGHT propose content not necessarily already in the CV —
        // they must cite real evidence from the verified profile, or they are dropped entirely rather
        // than risk showing a fabricated suggestion (never trust the AI to follow this on its own).
        boolean proposesNewContent = category == RecommendationCategory.SKILL_TO_HIGHLIGHT
                || category == RecommendationCategory.PROJECT_TO_HIGHLIGHT;
        if (proposesNewContent && evidence == null) {
            return null;
        }
        // Every other category must be grounded in either a quote from the existing CV or real
        // profile evidence — a recommendation with neither has nothing real behind it.
        if (!proposesNewContent && currentPhrasing == null && evidence == null) {
            return null;
        }

        return new RecommendationResponse(
                category,
                raw.title(),
                currentPhrasing,
                blankToNull(raw.suggestedPhrasing()),
                blankToName(raw.rationale(), raw.title()),
                priority,
                evidence);
    }

    private RecommendationCategory parseCategory(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return RecommendationCategory.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return null;
        }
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

    private Resume findOwnedResume(Long resumeId) {
        Long profileId = profileService.getOrCreateProfile().getId();
        return resumeRepository
                .findByIdAndUserProfileId(resumeId, profileId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found: " + resumeId));
    }

    private JobPosting findJobPosting(Long jobPostingId) {
        return jobPostingRepository.findByIdAndOwnerId(jobPostingId, currentUser.id())
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found: " + jobPostingId));
    }

    private void persistFailure(
            JobPosting jobPosting, Resume resume, String model, String promptVersion,
            String cacheKey, String profileVersionHash, String errorMessage) {
        Preparation failed = new Preparation();
        failed.setJobPosting(jobPosting);
        failed.setResume(resume);
        failed.setType(PreparationType.CV_SUGGESTION);
        failed.setProfileVersionHash(profileVersionHash);
        failed.setModelUsed(model == null || model.isBlank() ? "unconfigured" : model);
        failed.setPromptVersion(promptVersion);
        failed.setStatus(AnalysisStatus.FAILED);
        failed.setErrorMessage(errorMessage);
        failed.setCacheKey(cacheKey);
        preparationRepository.save(failed);
    }

    private CvOptimizationResponse toResponse(Preparation preparation) {
        List<RecommendationResponse> recommendations = preparation.getStatus() == AnalysisStatus.SUCCESS
                ? readJson(preparation.getContent())
                : List.of();
        return CvOptimizationResponse.from(preparation, recommendations);
    }

    private String buildCacheKey(
            JobPosting jobPosting, Resume resume, String model, String promptVersion,
            String profileVersionHash, JobAnalysis latestAnalysis) {
        String analysisPart = latestAnalysis != null ? latestAnalysis.getCacheKey() : "no-analysis";
        return sha256(currentUser.id() + "|" + jobPosting.getId() + "|" + resume.getId() + "|" + model + "|" + promptVersion + "|"
                + sha256(jobPosting.getFullText()) + "|" + sha256(resume.getExtractedText()) + "|"
                + profileVersionHash + "|" + analysisPart);
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }

    private String blankToName(String description, String name) {
        return (description == null || description.isBlank()) ? name : description;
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

    private String writeJson(List<RecommendationResponse> recommendations) {
        try {
            return objectMapper.writeValueAsString(recommendations);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not serialize validated CV optimization recommendations", ex);
        }
    }

    private List<RecommendationResponse> readJson(String json) {
        try {
            CollectionType listType = objectMapper.getTypeFactory()
                    .constructCollectionType(List.class, RecommendationResponse.class);
            return objectMapper.readValue(json, listType);
        } catch (Exception ex) {
            // Burada ancak önceden doğrulanmış, bu servis tarafından yazılmış veri okunur —
            // bozulmuşsa bu bir programlama hatasıdır, kullanıcıya gösterilecek bir AI hatası değil.
            throw new IllegalStateException("Stored CV optimization result is not valid JSON", ex);
        }
    }
}
