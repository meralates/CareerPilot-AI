package com.careerpilot.analysis;

import com.careerpilot.ai.AiException;
import com.careerpilot.ai.OpenRouterClient;
import com.careerpilot.ai.OpenRouterProperties;
import com.careerpilot.ai.PiiRedactor;
import com.careerpilot.ai.dto.AiCompletionRequest;
import com.careerpilot.ai.dto.AiCompletionResult;
import com.careerpilot.ai.prompt.JobAnalysisPromptV1;
import com.careerpilot.ai.schema.JobRequirementExtractionResult;
import com.careerpilot.ai.schema.JobRequirementExtractionResult.RawJobRequirementItem;
import com.careerpilot.ai.schema.JobRequirementExtractionValidator;
import com.careerpilot.analysis.dto.JobAnalysisResponse;
import com.careerpilot.common.BadRequestException;
import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.job.JobPosting;
import com.careerpilot.job.JobPostingRepository;
import com.careerpilot.profile.ProfileService;
import com.careerpilot.profile.Resume;
import com.careerpilot.profile.ResumeRepository;
import com.careerpilot.profile.ResumeType;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI iş ilanı uyumluluk analizinin tek giriş noktası (FR-04). AI yalnızca gereksinimleri çıkarır
 * ve her biri için nitel bir eşleştirme durumu üretir — ağırlıklandırma ve puan hesabı tamamen
 * backend'de, {@link TechnicalScoreCalculator} ile deterministik olarak yapılır.
 *
 * <p>Önbellek deseni {@code CvParsingService} ile aynıdır (bkz. V4 migration): yalnızca
 * {@code SUCCESS} satırlar {@code cacheKey} üzerinde eşsizdir, force re-analysis aynı cache key'e
 * sahip bir SUCCESS satırı üzerine insert-before-delete çatışmasına yol açmadan yerinde güncellenir.
 */
@Service
public class JobAnalysisService {

    private final JobPostingRepository jobPostingRepository;
    private final JobAnalysisRepository jobAnalysisRepository;
    private final RequirementRepository requirementRepository;
    private final ResumeRepository resumeRepository;
    private final ProfileService profileService;
    private final com.careerpilot.common.CurrentUser currentUser;
    private final ProfileSnapshotBuilder profileSnapshotBuilder;
    private final OpenRouterClient openRouterClient;
    private final OpenRouterProperties openRouterProperties;
    private final JobAnalysisPromptV1 promptTemplate;
    private final JobRequirementExtractionValidator extractionValidator;

    public JobAnalysisService(
            JobPostingRepository jobPostingRepository,
            JobAnalysisRepository jobAnalysisRepository,
            RequirementRepository requirementRepository,
            ResumeRepository resumeRepository,
            ProfileService profileService,
            com.careerpilot.common.CurrentUser currentUser,
            ProfileSnapshotBuilder profileSnapshotBuilder,
            OpenRouterClient openRouterClient,
            OpenRouterProperties openRouterProperties,
            JobAnalysisPromptV1 promptTemplate,
            JobRequirementExtractionValidator extractionValidator) {
        this.jobPostingRepository = jobPostingRepository;
        this.jobAnalysisRepository = jobAnalysisRepository;
        this.requirementRepository = requirementRepository;
        this.resumeRepository = resumeRepository;
        this.profileService = profileService;
        this.currentUser = currentUser;
        this.profileSnapshotBuilder = profileSnapshotBuilder;
        this.openRouterClient = openRouterClient;
        this.openRouterProperties = openRouterProperties;
        this.promptTemplate = promptTemplate;
        this.extractionValidator = extractionValidator;
    }

    @Transactional
    public JobAnalysisResponse analyze(Long jobPostingId, boolean force) {
        JobPosting jobPosting = findJobPosting(jobPostingId);
        Resume masterResume = findMasterResume();

        String model = openRouterProperties.getModel();
        String promptVersion = promptTemplate.version();
        String profileSnapshot = profileSnapshotBuilder.build(masterResume);
        String profileVersionHash = sha256(profileSnapshot);
        String cacheKey = buildCacheKey(jobPosting, model, promptVersion, profileVersionHash);

        if (!force) {
            Optional<JobAnalysis> cached = jobAnalysisRepository.findByCacheKeyAndStatus(cacheKey, AnalysisStatus.SUCCESS);
            if (cached.isPresent()) {
                return toResponse(cached.get());
            }
        }

        String redactedJobText = PiiRedactor.redact(jobPosting.getFullText());
        AiCompletionRequest aiRequest = new AiCompletionRequest(
                "job-analysis",
                promptTemplate.id(),
                promptVersion,
                promptTemplate.renderSystemPrompt(),
                promptTemplate.renderUserPrompt(Map.of(
                        "jobPostingText", redactedJobText,
                        "profileSummary", profileSnapshot)));

        AiCompletionResult completion;
        try {
            completion = openRouterClient.complete(aiRequest);
        } catch (AiException ex) {
            persistFailure(jobPosting, masterResume, model, promptVersion, cacheKey, profileVersionHash, ex.getMessage());
            throw ex;
        }

        JobRequirementExtractionResult validated;
        try {
            validated = extractionValidator.parseAndValidate(completion.content());
        } catch (AiException ex) {
            persistFailure(jobPosting, masterResume, completion.modelUsed(), promptVersion, cacheKey, profileVersionHash, ex.getMessage());
            throw ex;
        }

        return storeSuccess(jobPosting, masterResume, profileVersionHash, cacheKey, validated, completion, promptVersion);
    }

    /**
     * Doğrulanmış gereksinimleri kalıcılaştırır ve deterministik puanı hesaplar. {@link #analyze} ve birleşik
     * Dashboard analizi ({@code OpportunityAnalysisService}) aynı yolu kullanır — böylece iş kuralları tek yerde kalır.
     */
    @Transactional
    public JobAnalysisResponse storeSuccess(JobPosting jobPosting, Resume masterResume, String profileVersionHash,
            String cacheKey, JobRequirementExtractionResult validated, AiCompletionResult completion, String promptVersion) {
        // Yalnızca SUCCESS satırları önbellek anahtarıyla eşsizdir (bkz. V4 migration). Aynı
        // cache_key'e sahip bir SUCCESS satırı zaten varsa (force=true ile yeniden analiz),
        // yeni satır eklemek yerine yerinde güncellenir — Sprint 3A'daki insert-before-delete
        // flush sırası hatasını (bkz. CHALLENGES.md #19) burada da tekrarlamamak için önce eski
        // Requirement'lar silinir, sonra JobAnalysis güncellenip kaydedilir, en son yeni
        // Requirement'lar eklenir.
        JobAnalysis analysis = jobAnalysisRepository
                .findByCacheKeyAndStatus(cacheKey, AnalysisStatus.SUCCESS)
                .orElseGet(JobAnalysis::new);
        if (analysis.getId() != null) {
            requirementRepository.deleteByJobAnalysisId(analysis.getId());
        }
        analysis.setJobPosting(jobPosting);
        analysis.setResume(masterResume);
        analysis.setProfileVersionHash(profileVersionHash);
        analysis.setModelUsed(completion.modelUsed());
        analysis.setPromptVersion(promptVersion);
        analysis.setStatus(AnalysisStatus.SUCCESS);
        analysis.setErrorMessage(null);
        analysis.setInputTokens(completion.inputTokens());
        analysis.setOutputTokens(completion.outputTokens());
        analysis.setCacheKey(cacheKey);
        analysis.setOutdated(false);
        analysis = jobAnalysisRepository.save(analysis);

        List<Requirement> requirements = buildRequirements(validated, analysis);
        requirementRepository.saveAll(requirements);

        ScoringResult scoring = TechnicalScoreCalculator.calculate(requirements);
        analysis.setTechnicalScore(scoring.technicalScore());
        analysis.setCoverageRatio(scoring.coverageRate());
        analysis.setExperienceEligibility(scoring.experienceEligibility());
        analysis.setEducationEligibility(scoring.educationEligibility());
        analysis.setLanguageEligibility(scoring.languageEligibility());
        analysis = jobAnalysisRepository.save(analysis);

        return JobAnalysisResponse.from(analysis, requirements);
    }

    @Transactional
    public JobAnalysisResponse getLatest(Long jobPostingId) {
        return findLatestIfExists(jobPostingId)
                .orElseThrow(() -> new ResourceNotFoundException("No AI analysis yet for job posting: " + jobPostingId));
    }

    /**
     * {@link #getLatest} ile aynı işi yapar (outdated bayrağını tazeleme dahil) ama hiç analiz
     * yoksa istisna fırlatmak yerine {@code Optional.empty()} döner. Bulk Job Analysis (FR-06)
     * gibi BİRDEN FAZLA ilanı tek bir transaction içinde döngüyle kontrol eden çağıranlar için
     * bu metod zorunludur: {@code getLatest()}'in attığı {@link ResourceNotFoundException},
     * kendi {@code @Transactional} sınırından geçerken (REQUIRED propagation, aynı fiziksel
     * transaction'ı paylaşarak) ambient transaction'ı rollback-only olarak işaretler — çağıran
     * bunu hemen yakalasa bile, transaction zaten "bozulmuş" sayılır ve en sonunda commit
     * denendiğinde {@code UnexpectedRollbackException} fırlatılır. "Analiz edilmemiş ilan"
     * burada normal, sık karşılaşılan bir durum olduğu için istisna tabanlı akış kontrolü yerine
     * bu Optional dönüşü kullanılmalıdır.
     */
    @Transactional
    public Optional<JobAnalysisResponse> findLatestIfExists(Long jobPostingId) {
        JobPosting jobPosting = findJobPosting(jobPostingId);
        Optional<JobAnalysis> latest = jobAnalysisRepository
                .findFirstByJobPostingIdAndStatusOrderByCreatedAtDesc(jobPostingId, AnalysisStatus.SUCCESS);
        if (latest.isEmpty()) {
            return Optional.empty();
        }
        refreshOutdatedFlag(jobPosting, latest.get());
        return Optional.of(toResponse(latest.get()));
    }

    private void refreshOutdatedFlag(JobPosting jobPosting, JobAnalysis latest) {
        if (latest.isOutdated()) {
            return;
        }
        Resume masterResume = resumeRepository
                .findByUserProfileIdAndTypeOrderByVersionDesc(profileService.getOrCreateProfile().getId(), ResumeType.MASTER)
                .stream()
                .findFirst()
                .orElse(null);
        String profileSnapshot = profileSnapshotBuilder.build(masterResume);
        String profileVersionHash = sha256(profileSnapshot);
        String currentCacheKey = buildCacheKey(
                jobPosting, openRouterProperties.getModel(), promptTemplate.version(), profileVersionHash);
        if (!currentCacheKey.equals(latest.getCacheKey())) {
            latest.setOutdated(true);
            jobAnalysisRepository.save(latest);
        }
    }

    private List<Requirement> buildRequirements(JobRequirementExtractionResult validated, JobAnalysis analysis) {
        List<Requirement> requirements = validated.requirements().stream()
                .map(raw -> toRequirement(raw, analysis))
                .filter(java.util.Objects::nonNull)
                .toList();
        return dedupeTechnicalDuplicates(requirements);
    }

    /**
     * Aynı AI yanıtı içinde aynı teknik gereksinimin (SKILL/CERTIFICATION/SOFT_SKILL) birden fazla
     * kez, farklı büyük/küçük harf veya boşlukla çıkarılması (ör. "Java" iki satırda) çift sayıma
     * ve yeniden-analiz tutarsızlığına yol açar. {@code TechnologyNormalizer} ile aynı anahtar ve
     * {@code BulkJobAnalysisService}'teki aynı "en önemli olanı tut" kuralı kullanılarak tek bir
     * kayda indirgenir. EXPERIENCE/EDUCATION/LANGUAGE bu kuralın dışındadır — karşılaştırılabilir
     * kısa bir teknoloji adı taşımazlar ve farklı ifadeler genellikle gerçekten farklı koşullardır.
     */
    private List<Requirement> dedupeTechnicalDuplicates(List<Requirement> requirements) {
        List<Requirement> deduped = new ArrayList<>();
        Map<String, Integer> indexByKey = new LinkedHashMap<>();
        for (Requirement requirement : requirements) {
            if (!TechnicalScoreCalculator.TECHNICAL_CATEGORIES.contains(requirement.getCategory())) {
                deduped.add(requirement);
                continue;
            }
            String key = requirement.getCategory() + "|" + TechnologyNormalizer.normalize(requirement.getName());
            Integer existingIndex = indexByKey.get(key);
            if (existingIndex == null) {
                indexByKey.put(key, deduped.size());
                deduped.add(requirement);
            } else if (importanceRank(requirement.getImportance()) < importanceRank(deduped.get(existingIndex).getImportance())) {
                deduped.set(existingIndex, requirement);
            }
        }
        return deduped;
    }

    private int importanceRank(RequirementImportance importance) {
        return switch (importance) {
            case MANDATORY -> 0;
            case PREFERRED -> 1;
            case UNSPECIFIED -> 2;
        };
    }

    private Requirement toRequirement(RawJobRequirementItem raw, JobAnalysis analysis) {
        RequirementCategory category = parseCategory(raw.category());
        if (category == null) {
            // Kategorisi tanınamayan bir gereksinim güvenli biçimde sınıflandırılamaz — elenir
            // (bkz. CvExtractionValidator'daki aynı "eksik kimlik alanı -> ele" deseni).
            return null;
        }
        RequirementImportance importance = parseImportance(raw.importance());
        RequirementMatchStatus matchStatus = parseMatchStatus(raw.matchStatus());

        Requirement requirement = new Requirement();
        requirement.setJobAnalysis(analysis);
        requirement.setCategory(category);
        requirement.setName(raw.name());
        requirement.setRequirementText(blankToName(raw.description(), raw.name()));
        requirement.setMinimumLevel(blankToNull(raw.minimumLevel()));
        requirement.setImportance(importance);
        requirement.setMatchStatus(matchStatus);
        requirement.setSourceEvidence(blankToNull(raw.sourceEvidence()));
        // MISSING/UNVERIFIED için gösterilecek bir kanıt yoktur; AI talimata uymasa bile burada
        // backend tarafında da zorunlu kılınır (kanıtsız eşleşme asla gösterilmez).
        boolean canCiteEvidence = matchStatus == RequirementMatchStatus.MET || matchStatus == RequirementMatchStatus.PARTIAL;
        requirement.setUserEvidence(canCiteEvidence ? blankToNull(raw.userEvidence()) : null);
        requirement.setWeight(importance == RequirementImportance.MANDATORY ? new BigDecimal("2.00") : new BigDecimal("1.00"));
        return requirement;
    }

    private RequirementCategory parseCategory(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return RequirementCategory.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private RequirementImportance parseImportance(String raw) {
        if (raw == null) {
            return RequirementImportance.UNSPECIFIED;
        }
        try {
            return RequirementImportance.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return RequirementImportance.UNSPECIFIED;
        }
    }

    private RequirementMatchStatus parseMatchStatus(String raw) {
        if (raw == null) {
            return RequirementMatchStatus.UNVERIFIED;
        }
        try {
            return RequirementMatchStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return RequirementMatchStatus.UNVERIFIED;
        }
    }

    private String blankToName(String description, String name) {
        return (description == null || description.isBlank()) ? name : description;
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }

    private JobPosting findJobPosting(Long jobPostingId) {
        return jobPostingRepository.findByIdAndOwnerId(jobPostingId, currentUser.id())
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found: " + jobPostingId));
    }

    public Resume findMasterResume() {
        Long profileId = profileService.getOrCreateProfile().getId();
        return resumeRepository.findByUserProfileIdAndTypeOrderByVersionDesc(profileId, ResumeType.MASTER).stream()
                .findFirst()
                .orElseThrow(() -> new BadRequestException(
                        "No Master CV found. Add a Master CV to your profile before running an AI job analysis."));
    }

    private void persistFailure(
            JobPosting jobPosting, Resume resume, String model, String promptVersion,
            String cacheKey, String profileVersionHash, String errorMessage) {
        JobAnalysis failed = new JobAnalysis();
        failed.setJobPosting(jobPosting);
        failed.setResume(resume);
        failed.setProfileVersionHash(profileVersionHash);
        failed.setModelUsed(model == null || model.isBlank() ? "unconfigured" : model);
        failed.setPromptVersion(promptVersion);
        failed.setStatus(AnalysisStatus.FAILED);
        failed.setErrorMessage(errorMessage);
        failed.setCacheKey(cacheKey);
        jobAnalysisRepository.save(failed);
    }

    private JobAnalysisResponse toResponse(JobAnalysis analysis) {
        List<Requirement> requirements = requirementRepository.findByJobAnalysisIdOrderByIdAsc(analysis.getId());
        return JobAnalysisResponse.from(analysis, requirements);
    }

    /** Bu kullanıcı/ilan/profil sürümü için standart analiz önbellek anahtarı (iş detayı sayfasındaki akışla aynı). */
    public String analysisCacheKey(JobPosting jobPosting, String profileVersionHash) {
        return buildCacheKey(jobPosting, openRouterProperties.getModel(), promptTemplate.version(), profileVersionHash);
    }

    private String buildCacheKey(JobPosting jobPosting, String model, String promptVersion, String profileVersionHash) {
        return sha256(currentUser.id() + "|" + jobPosting.getId() + "|" + model + "|" + promptVersion + "|"
                + sha256(jobPosting.getFullText()) + "|" + profileVersionHash);
    }

    public static String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available on this JVM", ex);
        }
    }
}
