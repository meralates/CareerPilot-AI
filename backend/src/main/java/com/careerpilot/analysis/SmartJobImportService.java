package com.careerpilot.analysis;

import com.careerpilot.ai.AiException;
import com.careerpilot.ai.OpenRouterClient;
import com.careerpilot.ai.OpenRouterProperties;
import com.careerpilot.ai.PiiRedactor;
import com.careerpilot.ai.dto.AiCompletionRequest;
import com.careerpilot.ai.dto.AiCompletionResult;
import com.careerpilot.ai.prompt.JobExtractionPromptV1;
import com.careerpilot.ai.schema.JobPostingExtractionResult;
import com.careerpilot.ai.schema.JobPostingExtractionValidator;
import com.careerpilot.analysis.dto.SmartImportDtos.ExtractPreview;
import com.careerpilot.analysis.dto.SmartImportDtos.SaveResponse;
import com.careerpilot.common.CurrentUser;
import com.careerpilot.job.ImportOrigin;
import com.careerpilot.job.JobPosting;
import com.careerpilot.job.JobPostingRepository;
import com.careerpilot.job.JobPostingService;
import com.careerpilot.job.WorkMode;
import com.careerpilot.job.dto.JobPostingRequest;
import com.careerpilot.job.dto.JobPostingResponse;
import com.careerpilot.job.imports.JobImportService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Smart Job Import: ilan metninden alanları çıkarır (tek AI çağrısı, profil gerektirmez), kullanıcı önizleyip
 * düzenleyerek onaylar. Ek koruma (deterministik): şirket, lokasyon ve teknolojiler ilan metninde/URL'de
 * gerçekten geçmiyorsa AI'nın çıktısı atılır ve uyarı verilir — uydurma alan kaydedilmez.
 *
 * <p>"Save" ek AI çağrısı yapmaz. "Save &amp; Analyze" mevcut {@link JobAnalysisService}'i (gereksinim çıkarma +
 * profil eşleştirme) çağırır: o çağrı profil bağlamı gerektirdiği için önizleme çağrısıyla birleştirilemez; ancak
 * aynı metin için yeniden önizleme AI çağrısı yapmaz (bellek içi, kullanıcıya özel önbellek).
 * Kayıt ve analiz ayrı transaction'lardır: analiz başarısız olsa da ilan kaydedilmiş kalır.
 */
@Service
public class SmartJobImportService {

    private static final int CACHE_SIZE = 50;

    private final OpenRouterClient openRouterClient;
    private final OpenRouterProperties openRouterProperties;
    private final JobExtractionPromptV1 promptTemplate;
    private final JobPostingExtractionValidator validator;
    private final JobPostingRepository jobPostingRepository;
    private final JobPostingService jobPostingService;
    private final JobAnalysisService jobAnalysisService;
    private final CurrentUser currentUser;

    private final Map<String, ExtractPreview> cache = java.util.Collections.synchronizedMap(
            new LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, ExtractPreview> eldest) {
                    return size() > CACHE_SIZE;
                }
            });

    public SmartJobImportService(OpenRouterClient openRouterClient, OpenRouterProperties openRouterProperties,
            JobExtractionPromptV1 promptTemplate, JobPostingExtractionValidator validator,
            JobPostingRepository jobPostingRepository, JobPostingService jobPostingService,
            JobAnalysisService jobAnalysisService, CurrentUser currentUser) {
        this.openRouterClient = openRouterClient;
        this.openRouterProperties = openRouterProperties;
        this.promptTemplate = promptTemplate;
        this.validator = validator;
        this.jobPostingRepository = jobPostingRepository;
        this.jobPostingService = jobPostingService;
        this.jobAnalysisService = jobAnalysisService;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public ExtractPreview extract(String text, String url) {
        String cleanUrl = url == null || url.isBlank() ? null : url.trim();
        String cacheKey = sha256(currentUser.id() + "|" + openRouterProperties.getModel() + "|" + promptTemplate.version()
                + "|" + sha256(text) + "|" + cleanUrl);
        ExtractPreview cachedPreview = cache.get(cacheKey);
        if (cachedPreview != null) {
            return withDuplicate(cachedPreview, true);
        }

        AiCompletionResult completion = openRouterClient.complete(new AiCompletionRequest(
                "job-extraction", promptTemplate.id(), promptTemplate.version(), promptTemplate.renderSystemPrompt(),
                promptTemplate.renderUserPrompt(Map.of(
                        "jobPostingText", PiiRedactor.redact(text), "url", cleanUrl == null ? "" : cleanUrl))));
        JobPostingExtractionResult extracted = validator.parseAndValidate(completion.content());

        List<String> warnings = new ArrayList<>();
        String haystack = (text + " " + (cleanUrl == null ? "" : cleanUrl)).toLowerCase(Locale.ROOT);
        String company = verified("Company", extracted.company(), haystack, warnings);
        String location = verified("Location", extracted.location(), haystack, warnings);
        List<String> tech = extracted.technicalRequirements().stream()
                .filter(t -> {
                    boolean present = haystack.contains(t.toLowerCase(Locale.ROOT));
                    if (!present) {
                        warnings.add("Technology \"" + t + "\" was not found in the posting text and was dropped.");
                    }
                    return present;
                }).toList();

        List<String> missing = new ArrayList<>();
        track(missing, "company", company);
        track(missing, "position", extracted.jobTitle());
        track(missing, "location", location);
        track(missing, "workMode", extracted.workModel());
        track(missing, "employmentType", extracted.employmentType());
        track(missing, "seniority", extracted.seniority());
        track(missing, "experienceRequirements", extracted.experienceRequirements());
        track(missing, "deadline", extracted.applicationDeadline());
        track(missing, "source", extracted.source());
        if (tech.isEmpty()) {
            missing.add("technicalRequirements");
        }

        ExtractPreview preview = new ExtractPreview(company, extracted.jobTitle(), location, extracted.workModel(),
                extracted.employmentType(), extracted.seniority(), extracted.experienceRequirements(),
                extracted.applicationDeadline(), tech, extracted.source(), cleanUrl, text, missing, warnings,
                null, false, completion.modelUsed());
        cache.put(cacheKey, preview);
        return withDuplicate(preview, false);
    }

    /** Kayıt: ilan SMART_IMPORT kaynaklı kaydedilir (başvuru değildir); isteğe bağlı olarak ardından analiz çalışır. */
    public SaveResponse save(JobPostingRequest request, boolean analyze) {
        JobPostingResponse saved = jobPostingService.create(request, ImportOrigin.SMART_IMPORT, null);
        if (!analyze) {
            return new SaveResponse(saved, null, null);
        }
        try {
            return new SaveResponse(saved, jobAnalysisService.analyze(saved.id(), false), null);
        } catch (AiException | com.careerpilot.common.BadRequestException ex) {
            return new SaveResponse(saved, null, ex.getMessage());
        }
    }

    private ExtractPreview withDuplicate(ExtractPreview base, boolean cached) {
        Long duplicate = base.company() == null || base.position() == null ? null
                : findDuplicate(base.company(), base.position(), base.location(), base.url());
        return new ExtractPreview(base.company(), base.position(), base.location(), base.workMode(), base.employmentType(),
                base.seniority(), base.experienceRequirements(), base.deadline(), base.technicalRequirements(),
                base.source(), base.url(), base.fullText(), base.missingFields(), base.warnings(), duplicate, cached,
                base.modelUsed());
    }

    private Long findDuplicate(String company, String position, String location, String url) {
        String key = JobImportService.identityKey(company, position, location);
        String urlKey = url == null ? null : JobImportService.normalizeUrl(url);
        for (JobPosting existing : jobPostingRepository.search(currentUser.id(), null, null, (WorkMode) null, Pageable.unpaged())) {
            boolean sameUrl = urlKey != null && existing.getUrl() != null
                    && JobImportService.normalizeUrl(existing.getUrl()).equals(urlKey);
            if (sameUrl || JobImportService.identityKey(existing.getCompany(), existing.getPosition(), existing.getLocation()).equals(key)) {
                return existing.getId();
            }
        }
        return null;
    }

    private String verified(String label, String value, String haystack, List<String> warnings) {
        if (value == null) {
            return null;
        }
        if (haystack.contains(value.toLowerCase(Locale.ROOT))) {
            return value;
        }
        warnings.add(label + " \"" + value + "\" was not found in the posting text and was dropped.");
        return null;
    }

    private void track(List<String> missing, String field, String value) {
        if (value == null || value.isBlank()) {
            missing.add(field);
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
