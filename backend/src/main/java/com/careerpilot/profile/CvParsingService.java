package com.careerpilot.profile;

import com.careerpilot.ai.AiException;
import com.careerpilot.ai.OpenRouterClient;
import com.careerpilot.ai.OpenRouterProperties;
import com.careerpilot.ai.PiiRedactor;
import com.careerpilot.ai.dto.AiCompletionRequest;
import com.careerpilot.ai.dto.AiCompletionResult;
import com.careerpilot.ai.prompt.CvParsingPromptV1;
import com.careerpilot.ai.schema.CvExtractionResult;
import com.careerpilot.ai.schema.CvExtractionValidator;
import com.careerpilot.common.BadRequestException;
import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.profile.dto.ApplyParseRequest;
import com.careerpilot.profile.dto.ApplyParseResultResponse;
import com.careerpilot.profile.dto.ResumeParseResultResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI CV ayrıştırmasının tek giriş noktası. {@code extractedData} hiçbir zaman doğrudan
 * {@code Education}/{@code WorkExperience}/{@code Skill}/... tablolarına yazılmaz — bu servis
 * sonucu bir {@link ResumeParseResult} olarak saklar (önizleme/onay bekleme alanı), gerçek
 * profil kayıtları yalnızca {@link #apply} ile ve yalnızca kullanıcının gönderdiği alt küme
 * için oluşturulur.
 */
@Service
public class CvParsingService {

    /** Tam bir CV'nin yapılandırılmış JSON çıktısı varsayılan 2000 token'a sığmayabilir. */
    private static final int CV_PARSING_MAX_OUTPUT_TOKENS = 4000;

    private final ResumeRepository resumeRepository;
    private final ResumeParseResultRepository parseResultRepository;
    private final ProfileService profileService;
    private final com.careerpilot.common.CurrentUser currentUser;
    private final OpenRouterClient openRouterClient;
    private final OpenRouterProperties openRouterProperties;
    private final CvParsingPromptV1 promptTemplate;
    private final CvExtractionValidator extractionValidator;
    private final ObjectMapper objectMapper;
    private final EducationService educationService;
    private final WorkExperienceService workExperienceService;
    private final CertificateService certificateService;
    private final SkillService skillService;
    private final ProjectService projectService;
    private final LanguageService languageService;

    public CvParsingService(
            ResumeRepository resumeRepository,
            ResumeParseResultRepository parseResultRepository,
            ProfileService profileService,
            com.careerpilot.common.CurrentUser currentUser,
            OpenRouterClient openRouterClient,
            OpenRouterProperties openRouterProperties,
            CvParsingPromptV1 promptTemplate,
            CvExtractionValidator extractionValidator,
            ObjectMapper objectMapper,
            EducationService educationService,
            WorkExperienceService workExperienceService,
            CertificateService certificateService,
            SkillService skillService,
            ProjectService projectService,
            LanguageService languageService) {
        this.resumeRepository = resumeRepository;
        this.parseResultRepository = parseResultRepository;
        this.profileService = profileService;
        this.currentUser = currentUser;
        this.openRouterClient = openRouterClient;
        this.openRouterProperties = openRouterProperties;
        this.promptTemplate = promptTemplate;
        this.extractionValidator = extractionValidator;
        this.objectMapper = objectMapper;
        this.educationService = educationService;
        this.workExperienceService = workExperienceService;
        this.certificateService = certificateService;
        this.skillService = skillService;
        this.projectService = projectService;
        this.languageService = languageService;
    }

    // noRollbackFor: AI hatasında FAILED kaydı (hata nedeni) commit edilmeli; aksi halde istisna
    // transaction'ı geri alır ve başarısız deneme hiç saklanmaz (Sprint 5 bulgusu).
    @Transactional(noRollbackFor = AiException.class)
    public ResumeParseResultResponse parse(Long resumeId, boolean force) {
        Resume resume = findOwnedResume(resumeId);
        String extractedText = resume.getExtractedText();
        if (extractedText == null || extractedText.isBlank()) {
            throw new BadRequestException("This resume has no extracted text to parse yet");
        }

        String model = openRouterProperties.getModel();
        String promptVersion = promptTemplate.version();
        String cacheKey = buildCacheKey(resumeId, model, promptVersion, extractedText);

        if (!force) {
            var cached = parseResultRepository.findByCacheKeyAndStatus(cacheKey, ParseStatus.SUCCESS);
            if (cached.isPresent()) {
                return toResponse(cached.get());
            }
        }

        String redactedText = PiiRedactor.redact(extractedText);
        AiCompletionRequest aiRequest = new AiCompletionRequest(
                "cv-parsing",
                promptTemplate.id(),
                promptVersion,
                promptTemplate.renderSystemPrompt(),
                promptTemplate.renderUserPrompt(Map.of("cvText", redactedText)),
                CV_PARSING_MAX_OUTPUT_TOKENS);

        AiCompletionResult completion;
        try {
            completion = openRouterClient.complete(aiRequest);
        } catch (AiException ex) {
            persistFailure(resume, model, promptVersion, cacheKey, ex.getMessage());
            throw ex;
        }

        CvExtractionResult validated;
        try {
            validated = extractionValidator.parseAndValidate(completion.content());
        } catch (AiException ex) {
            persistFailure(resume, completion.modelUsed(), promptVersion, cacheKey, ex.getMessage());
            throw ex;
        }

        // Yalnızca SUCCESS satırları önbellek anahtarıyla eşsizdir (bkz. V3 migration). force=true
        // ile yeniden çalıştırılan bir ayrıştırma varsa önceki SUCCESS satırı silinip yeniden
        // eklenmez (Hibernate'in varsayılan flush sırası insert'leri delete'lerden önce uyguladığı
        // için bu, aynı transaction içinde unique constraint ihlaline yol açardı) — bunun yerine
        // aynı satır yerinde güncellenir.
        ResumeParseResult result = parseResultRepository
                .findByCacheKeyAndStatus(cacheKey, ParseStatus.SUCCESS)
                .orElseGet(ResumeParseResult::new);
        result.setResume(resume);
        result.setModelUsed(completion.modelUsed());
        result.setPromptVersion(promptVersion);
        result.setStatus(ParseStatus.SUCCESS);
        result.setExtractedData(writeJson(validated));
        result.setInputTokens(completion.inputTokens());
        result.setOutputTokens(completion.outputTokens());
        result.setCacheKey(cacheKey);

        return toResponse(parseResultRepository.save(result));
    }

    @Transactional
    public ResumeParseResultResponse getLatest(Long resumeId) {
        Resume resume = findOwnedResume(resumeId);
        return parseResultRepository.findByResumeIdOrderByCreatedAtDesc(resume.getId()).stream()
                .findFirst()
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("No parse result yet for resume: " + resumeId));
    }

    @Transactional
    public ApplyParseResultResponse apply(Long resumeId, Long parseResultId, ApplyParseRequest request) {
        Resume resume = findOwnedResume(resumeId);
        ResumeParseResult parseResult = parseResultRepository
                .findByIdAndResumeId(parseResultId, resume.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Parse result not found: " + parseResultId));
        if (parseResult.getStatus() != ParseStatus.SUCCESS) {
            throw new BadRequestException("Cannot apply a failed parse result");
        }

        int educationCreated = createAll(request.education(), educationService::create);
        int workExperienceCreated = createAll(request.workExperience(), workExperienceService::create);
        int certificatesCreated = createAll(request.certificates(), certificateService::create);
        int skillsCreated = createAll(request.skills(), skillService::create);
        int projectsCreated = createAll(request.projects(), projectService::create);
        int languagesCreated = createAll(request.languages(), languageService::create);

        return new ApplyParseResultResponse(
                educationCreated, workExperienceCreated, certificatesCreated,
                skillsCreated, projectsCreated, languagesCreated);
    }

    private <T> int createAll(List<T> items, Consumer<T> creator) {
        if (items == null || items.isEmpty()) {
            return 0;
        }
        items.forEach(creator);
        return items.size();
    }

    private Resume findOwnedResume(Long id) {
        Long profileId = profileService.getOrCreateProfile().getId();
        return resumeRepository
                .findByIdAndUserProfileId(id, profileId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found: " + id));
    }

    private void persistFailure(Resume resume, String model, String promptVersion, String cacheKey, String errorMessage) {
        ResumeParseResult failed = new ResumeParseResult();
        failed.setResume(resume);
        failed.setModelUsed(model == null || model.isBlank() ? "unconfigured" : model);
        failed.setPromptVersion(promptVersion);
        failed.setStatus(ParseStatus.FAILED);
        failed.setErrorMessage(errorMessage);
        failed.setCacheKey(cacheKey);
        parseResultRepository.save(failed);
    }

    private ResumeParseResultResponse toResponse(ResumeParseResult entity) {
        CvExtractionResult data = null;
        if (entity.getStatus() == ParseStatus.SUCCESS && entity.getExtractedData() != null) {
            data = readJson(entity.getExtractedData());
        }
        return new ResumeParseResultResponse(
                entity.getId(),
                entity.getResume().getId(),
                entity.getStatus(),
                entity.getModelUsed(),
                entity.getPromptVersion(),
                data,
                entity.getErrorMessage(),
                entity.getInputTokens(),
                entity.getOutputTokens(),
                entity.getCreatedAt());
    }

    private String buildCacheKey(Long resumeId, String model, String promptVersion, String extractedText) {
        return sha256(currentUser.id() + "|" + resumeId + "|" + model + "|" + promptVersion + "|" + sha256(extractedText));
    }

    private String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available on this JVM", ex);
        }
    }

    private String writeJson(CvExtractionResult result) {
        try {
            return objectMapper.writeValueAsString(result);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not serialize validated CV extraction result", ex);
        }
    }

    private CvExtractionResult readJson(String json) {
        try {
            return objectMapper.readValue(json, CvExtractionResult.class);
        } catch (Exception ex) {
            // Burada ancak önceden doğrulanmış, bu servis tarafından yazılmış veri okunur —
            // bozulmuşsa bu bir programlama hatasıdır, kullanıcıya gösterilecek bir AI hatası değil.
            throw new IllegalStateException("Stored parse result is not valid JSON", ex);
        }
    }
}
