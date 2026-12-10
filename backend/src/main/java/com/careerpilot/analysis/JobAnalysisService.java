package com.careerpilot.analysis;

import com.careerpilot.ai.AiException;
import com.careerpilot.ai.OpenRouterClient;
import com.careerpilot.ai.OpenRouterProperties;
import com.careerpilot.ai.PiiRedactor;
import com.careerpilot.ai.dto.AiCompletionRequest;
import com.careerpilot.ai.dto.AiCompletionResult;
import com.careerpilot.ai.prompt.JobAnalysisPromptV1;
import com.careerpilot.ai.prompt.OpportunityAnalysisPromptV1;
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
    private final OpportunityAnalysisPromptV1 opportunityPrompt;
    private final com.careerpilot.profile.WorkExperienceRepository workExperienceRepository;
    private final com.careerpilot.common.AiPreferences preferences;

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
            JobRequirementExtractionValidator extractionValidator,
            OpportunityAnalysisPromptV1 opportunityPrompt,
            com.careerpilot.profile.WorkExperienceRepository workExperienceRepository,
            com.careerpilot.common.AiPreferences preferences) {
        this.preferences = preferences;
        this.workExperienceRepository = workExperienceRepository;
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
        this.opportunityPrompt = opportunityPrompt;
    }

    @Transactional
    public JobAnalysisResponse analyze(Long jobPostingId, boolean force) {
        JobPosting jobPosting = findJobPosting(jobPostingId);
        Resume masterResume = findMasterResume();

        String model = openRouterProperties.getModel();
        String promptVersion = promptTemplate.version();
        String profileSnapshot = profileSnapshotBuilder.build(masterResume);
        String profileVersionHash = sha256(profileSnapshot);
        String cacheKey = buildCacheKey(AnalysisRules.VERSION, jobPosting, promptVersion, profileVersionHash, preferences.language());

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
                com.careerpilot.ai.prompt.LanguageDirective.apply(promptTemplate.renderSystemPrompt(), preferences.language()),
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

        return storeSuccess(jobPosting, masterResume, profileVersionHash, cacheKey, validated, completion, promptVersion,
                (requirements, analysis) -> {
                    List<Requirement> adjusted = new ArrayList<>(requirements);
                    JobPostingContext.removeContextOnly(adjusted, jobPosting.getFullText(), new ArrayList<>());
                    ExperienceFacts experience = experienceFacts();
                    adjusted.stream().filter(r -> r.getCategory() == RequirementCategory.EXPERIENCE).forEach(r ->
                            RequirementEvidenceGuard.guardExperience(r, jobPosting.getFullText(), experience, new ArrayList<>()));
                    return adjusted;
                });
    }

    /** Puanlamadan ÖNCE gereksinimleri düzeltebilen bir adım (kanıt koruması): bkz. {@link RequirementEvidenceGuard}. */
    @FunctionalInterface
    public interface RequirementAdjuster {
        List<Requirement> adjust(List<Requirement> requirements, JobAnalysis analysis);
    }

    /**
     * Doğrulanmış gereksinimleri kalıcılaştırır ve deterministik puanı hesaplar. {@link #analyze} ve birleşik
     * Dashboard analizi ({@code OpportunityAnalysisService}) aynı yolu kullanır — böylece iş kuralları tek yerde kalır.
     */
    @Transactional
    public JobAnalysisResponse storeSuccess(JobPosting jobPosting, Resume masterResume, String profileVersionHash,
            String cacheKey, JobRequirementExtractionResult validated, AiCompletionResult completion, String promptVersion,
            RequirementAdjuster adjuster) {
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

        List<Requirement> requirements = adjuster.adjust(buildRequirements(validated, analysis), analysis);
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
        // Yalnızca profil/CV/ilan/model değişimi "outdated" sayılır. Kural/prompt sürümü (Dashboard'da rulesOutdated olarak
        // gösterilir) ve dil tercihi değişimi saymaz; bu yüzden önceki sürümlerin ve her dilin anahtarı tanınır.
        boolean current = currentKeys(jobPosting, profileVersionHash, profileSnapshotBuilder.supplement())
                .contains(latest.getCacheKey());
        if (!current) {
            latest.setOutdated(true);
            jobAnalysisRepository.save(latest);
        }
    }

    /** Belirli bir analiz sürümü (ilanın sahibi doğrulanır). */
    @Transactional
    public Optional<JobAnalysisResponse> findOwnedById(Long jobPostingId, Long analysisId) {
        findJobPosting(jobPostingId);
        return jobAnalysisRepository.findById(analysisId)
                .filter(a -> a.getJobPosting().getId().equals(jobPostingId) && a.getStatus() == AnalysisStatus.SUCCESS)
                .map(this::toResponse);
    }

    private List<Requirement> buildRequirements(JobRequirementExtractionResult validated, JobAnalysis analysis) {
        List<Requirement> requirements = validated.requirements().stream()
                .map(raw -> toRequirement(raw, analysis))
                .filter(java.util.Objects::nonNull)
                .toList();
        return normalizeGroups(dedupeTechnicalDuplicates(requirements));
    }

    /** AI'nin verdiği grup etiketini güvenli biçime getirir; tek üyeli etiketler (grup değil) temizlenir. */
    private List<Requirement> normalizeGroups(List<Requirement> requirements) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Requirement r : requirements) {
            String label = sanitizeGroup(r.getAlternativeGroup());
            r.setAlternativeGroup(label);
            if (label != null) {
                counts.merge(label, 1, Integer::sum);
            }
        }
        requirements.stream().filter(r -> r.getAlternativeGroup() != null && counts.get(r.getAlternativeGroup()) < 2)
                .forEach(r -> r.setAlternativeGroup(null));
        return requirements;
    }

    private static String sanitizeGroup(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String label = raw.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (label.isEmpty()) {
            return null;
        }
        return label.length() > 40 ? label.substring(0, 40) : label;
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
            // Aynı teknoloji farklı adlarla ("REST API" / "RESTful services") iki kez puanlanmasın: katalog anahtarı önceliklidir.
            String key = requirement.getCategory() + "|" + TechnologyCatalog.findForRequirementName(requirement.getName())
                    .map(TechnologyCatalog.Entry::id).orElseGet(() -> TechnologyNormalizer.normalize(requirement.getName()));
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
        requirement.setAlternativeGroup(raw.alternativeGroup());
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

    /** Oturumdaki kullanıcının kayıtlı çalışma dönemleri. */
    public ExperienceFacts experienceFacts() {
        java.time.LocalDate today = java.time.LocalDate.now();
        return ExperienceFacts.of(workExperienceRepository
                .findByUserProfileIdOrderByStartDateDesc(profileService.getOrCreateProfile().getId()).stream()
                .filter(w -> w.getStartDate() != null)
                .map(w -> new ExperienceFacts.Span(w.getStartDate(),
                        w.isCurrent() || w.getEndDate() == null ? today : w.getEndDate(),
                        w.getEmploymentType() == com.careerpilot.profile.EmploymentType.INTERNSHIP,
                        w.getTitle() + " " + (w.getDescription() == null ? "" : w.getDescription())))
                .filter(s -> s.end().isAfter(s.start()))
                .toList());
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

    /** Birleşik Dashboard analizinin önbellek anahtarı: kendi prompt sürümünü, ek profil verilerini ve dili içerir. */
    public String opportunityCacheKey(JobPosting jobPosting, String profileVersionHash, String profileSupplement) {
        return buildCacheKey(AnalysisRules.VERSION, jobPosting, opportunityPrompt.id() + "/" + opportunityPrompt.version(),
                profileVersionHash + "|" + sha256(profileSupplement), preferences.language());
    }

    private String buildCacheKey(String rules, JobPosting jobPosting, String promptVersion, String profileVersionHash,
            com.careerpilot.common.AnalysisLanguage language) {
        return sha256((rules.isEmpty() ? "" : rules + "|") + currentUser.id() + "|" + jobPosting.getId() + "|"
                + openRouterProperties.getModel() + "|" + promptVersion + "|" + sha256(jobPosting.getFullText()) + "|"
                + profileVersionHash + language.cacheSuffix());
    }

    /** Aynı ilan metni + profil + model için, bilinen tüm kural/prompt sürümleri ve dillerdeki anahtarlar. */
    private java.util.Set<String> currentKeys(JobPosting jobPosting, String profileVersionHash, String supplement) {
        java.util.Set<String> keys = new java.util.HashSet<>();
        String withSupplement = profileVersionHash + "|" + sha256(supplement);
        for (var language : com.careerpilot.common.AnalysisLanguage.values()) {
            for (String rules : List.of(AnalysisRules.VERSION, "r3", "r2", "r1", "")) {
                keys.add(buildCacheKey(rules, jobPosting, promptTemplate.version(), profileVersionHash, language));
                for (String prompt : List.of(opportunityPrompt.version(), "v3", "v2", "v1")) {
                    keys.add(buildCacheKey(rules, jobPosting, opportunityPrompt.id() + "/" + prompt, withSupplement, language));
                }
            }
        }
        return keys;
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
