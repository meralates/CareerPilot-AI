package com.careerpilot.analysis.opportunity;

import com.careerpilot.ai.OpenRouterClient;
import com.careerpilot.ai.OpenRouterProperties;
import com.careerpilot.ai.PiiRedactor;
import com.careerpilot.ai.dto.AiCompletionRequest;
import com.careerpilot.ai.dto.AiCompletionResult;
import com.careerpilot.ai.prompt.OpportunityAnalysisPromptV1;
import com.careerpilot.ai.schema.JobRequirementExtractionResult;
import com.careerpilot.ai.schema.OpportunityAnalysisResult;
import com.careerpilot.ai.schema.OpportunityAnalysisResult.RawJob;
import com.careerpilot.ai.schema.OpportunityAnalysisValidator;
import com.careerpilot.analysis.AnalysisRules;
import com.careerpilot.analysis.AnalysisStatus;
import com.careerpilot.analysis.ExperienceFacts;
import com.careerpilot.analysis.JobAnalysis;
import com.careerpilot.analysis.JobPostingContext;
import com.careerpilot.analysis.OpportunityIdentity;
import com.careerpilot.analysis.JobAnalysisRepository;
import com.careerpilot.analysis.JobAnalysisService;
import com.careerpilot.analysis.ProfileSnapshotBuilder;
import com.careerpilot.analysis.RequirementEvidenceGuard;
import com.careerpilot.analysis.RequirementImportance;
import com.careerpilot.analysis.TechnologyCatalog;
import com.careerpilot.analysis.TechnologyNormalizer;
import com.careerpilot.analysis.RequirementMatchStatus;
import com.careerpilot.analysis.dto.JobAnalysisResponse;
import com.careerpilot.analysis.dto.RequirementResponse;
import com.careerpilot.analysis.opportunity.OpportunityDtos.AnalyzeRequest;
import com.careerpilot.analysis.opportunity.OpportunityDtos.CvStrategy;
import com.careerpilot.analysis.opportunity.OpportunityDtos.JobSummary;
import com.careerpilot.analysis.opportunity.OpportunityDtos.Meta;
import com.careerpilot.analysis.opportunity.OpportunityDtos.NetworkIntelligence;
import com.careerpilot.analysis.opportunity.OpportunityDtos.NetworkMatch;
import com.careerpilot.analysis.opportunity.OpportunityDtos.NextAction;
import com.careerpilot.analysis.opportunity.OpportunityDtos.OpportunityResponse;
import com.careerpilot.analysis.opportunity.OpportunityDtos.ProjectRecommendation;
import com.careerpilot.analysis.opportunity.OpportunityDtos.SaveResult;
import com.careerpilot.analysis.opportunity.OpportunityDtos.StoredStrategy;
import com.careerpilot.common.BadRequestException;
import com.careerpilot.common.CurrentUser;
import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.job.ApplicationRepository;
import com.careerpilot.job.ApplicationSource;
import com.careerpilot.job.ApplicationStatus;
import com.careerpilot.job.ImportOrigin;
import com.careerpilot.job.JobPosting;
import com.careerpilot.job.JobPostingRepository;
import com.careerpilot.job.ApplicationService;
import com.careerpilot.job.TechnicalRequirementsCodec;
import com.careerpilot.job.WorkMode;
import com.careerpilot.job.dto.ApplicationRequest;
import com.careerpilot.job.fetch.JobPageFetcher;
import com.careerpilot.job.fetch.JobPageUnreadableException;
import com.careerpilot.network.CompanyNameMatcher.Confidence;
import com.careerpilot.network.NetworkCompanyMatchService;
import com.careerpilot.profile.EmploymentType;
import com.careerpilot.profile.ProfileService;
import com.careerpilot.profile.Project;
import com.careerpilot.profile.ProjectRepository;
import com.careerpilot.profile.Resume;
import com.careerpilot.profile.Skill;
import com.careerpilot.profile.SkillRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Dashboard "AI Job Analyzer" (Sprint 7): tek bir kullanıcı aksiyonuyla (URL veya ilan metni) ilan alanlarını,
 * deterministik uyumluluk puanını, kişiselleştirilmiş CV stratejisini, portföy önerilerini, ağ eşleşmelerini ve
 * aksiyonları üretir. TEK AI çağrısı yapar; AI yalnızca çıkarma/üretim yapar, puan ve ağ eşleşmesi backend'dedir.
 *
 * <p>Güvenlik/kalite: URL içeriği güvenilmeyen veridir (prompt injection sarmalayıcısı); okunamayan/kısa ilan için
 * AI çağrılmaz; AI çıktısı gerçek profil kayıtlarına karşı doğrulanır (olmayan proje, CV'de geçmeyen "mevcut ifade",
 * kaynakta olmayan sayı/metrik atılır). İlan, kullanıcı kaydedene kadar <em>draft</em>'tır ve başvuru değildir.
 * AI çağrısı transaction dışında yapılır (bağlantı tutulmaz); kalıcılaştırma tek transaction'dadır.
 */
@Service
public class OpportunityAnalysisService {

    static final int MIN_TEXT_CHARS = 150;
    static final int MAX_TEXT_CHARS = 12000;
    private static final int AI_MAX_OUTPUT_TOKENS = 4500;
    private static final Pattern NUMBER = Pattern.compile("\\d+(?:[.,]\\d+)?%?");
    private static final Set<String> SKILL_ACTIONS = Set.of("ADD_PROMINENTLY", "MOVE_UP", "MOVE_DOWN");
    private static final Set<String> ACTION_TYPES = Set.of("REVISE_CV", "HIGHLIGHT_PROJECT", "STUDY_SKILL", "ADD_LEARNING_GOAL", "OTHER");
    private static final Set<String> PRIORITIES = Set.of("HIGH", "MEDIUM", "LOW");

    private final JobPageFetcher fetcher;
    private final JobAnalysisService jobAnalysisService;
    private final ProfileSnapshotBuilder profileSnapshotBuilder;
    private final ProfileService profileService;
    private final OpenRouterClient openRouterClient;
    private final OpenRouterProperties properties;
    private final OpportunityAnalysisPromptV1 prompt;
    private final OpportunityAnalysisValidator validator;
    private final JobPostingRepository jobPostingRepository;
    private final JobAnalysisRepository jobAnalysisRepository;
    private final OpportunityAnalysisRepository opportunityRepository;
    private final ProjectRepository projectRepository;
    private final SkillRepository skillRepository;
    private final ApplicationRepository applicationRepository;
    private final ApplicationService applicationService;
    private final NetworkCompanyMatchService networkMatchService;
    private final CurrentUser currentUser;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate tx;
    private final com.careerpilot.common.AiPreferences preferences;

    public OpportunityAnalysisService(JobPageFetcher fetcher, JobAnalysisService jobAnalysisService,
            ProfileSnapshotBuilder profileSnapshotBuilder, ProfileService profileService,
            OpenRouterClient openRouterClient, OpenRouterProperties properties, OpportunityAnalysisPromptV1 prompt,
            OpportunityAnalysisValidator validator, JobPostingRepository jobPostingRepository,
            JobAnalysisRepository jobAnalysisRepository, OpportunityAnalysisRepository opportunityRepository,
            ProjectRepository projectRepository, SkillRepository skillRepository,
            ApplicationRepository applicationRepository, ApplicationService applicationService,
            NetworkCompanyMatchService networkMatchService, CurrentUser currentUser, ObjectMapper objectMapper,
            PlatformTransactionManager transactionManager, com.careerpilot.common.AiPreferences preferences) {
        this.preferences = preferences;
        this.fetcher = fetcher;
        this.jobAnalysisService = jobAnalysisService;
        this.profileSnapshotBuilder = profileSnapshotBuilder;
        this.profileService = profileService;
        this.openRouterClient = openRouterClient;
        this.properties = properties;
        this.prompt = prompt;
        this.validator = validator;
        this.jobPostingRepository = jobPostingRepository;
        this.jobAnalysisRepository = jobAnalysisRepository;
        this.opportunityRepository = opportunityRepository;
        this.projectRepository = projectRepository;
        this.skillRepository = skillRepository;
        this.applicationRepository = applicationRepository;
        this.applicationService = applicationService;
        this.networkMatchService = networkMatchService;
        this.currentUser = currentUser;
        this.objectMapper = objectMapper;
        this.tx = new TransactionTemplate(transactionManager);
    }

    /** Hazırlık aşamasının sonucu: önbellekte tam sonuç varsa {@code cached} dolu, yoksa AI için gerekli bağlam. */
    private record Prepared(OpportunityResponse cached, String snapshot, String profileHash, String supplement,
            Long existingPostingId) {
    }

    public OpportunityResponse analyze(AnalyzeRequest request) {
        SmartInput.Resolved resolved = SmartInput.resolve(request);
        String url = resolved.url();
        String pasted = resolved.text();
        if (url == null && pasted == null) {
            throw new BadRequestException("Paste a job posting link or the full job description.");
        }
        if (pasted == null && SmartInput.isLinkedIn(url)) {
            // LinkedIn'e hiçbir istek atılmaz; kullanıcı aynı alana ilan metnini yapıştırarak devam eder.
            throw new JobPageUnreadableException(SmartInput.LINKEDIN_MESSAGE);
        }
        if (url != null && url.length() > 2000) {
            throw new BadRequestException("This link is too long to read. Paste the job description text instead.");
        }

        // 1) İlan metnini al — AI'ye gitmeden önce. URL okunamazsa JobPageUnreadableException (422) fırlar.
        String jobText = pasted != null ? pasted : fetcher.fetch(url).text();
        jobText = cleanText(jobText);
        if (jobText.length() < MIN_TEXT_CHARS) {
            throw new BadRequestException("The job description is too short to analyze (at least " + MIN_TEXT_CHARS
                    + " characters). Paste the full job description text.");
        }
        if (jobText.length() > MAX_TEXT_CHARS) {
            jobText = jobText.substring(0, MAX_TEXT_CHARS);
        }
        final String text = jobText;
        final String contentHash = JobAnalysisService.sha256(text.toLowerCase(Locale.ROOT).replaceAll("\\s+", " "));

        // 2) Önbellek: aynı kullanıcı + ilan metni + profil/portföy + model + prompt + kural sürümü → AI çağrısı yok.
        Prepared prepared = tx.execute(status -> prepare(contentHash, request.forced()));
        if (prepared.cached() != null) {
            return prepared.cached();
        }

        // 3) Tek AI çağrısı (transaction dışı).
        long startedAt = System.currentTimeMillis();
        AiCompletionResult completion = openRouterClient.complete(new AiCompletionRequest(
                "opportunity-analysis", prompt.id(), prompt.version(),
                com.careerpilot.ai.prompt.LanguageDirective.apply(prompt.renderSystemPrompt(), preferences.language()),
                prompt.renderUserPrompt(Map.of(
                        "jobPostingText", PiiRedactor.redact(text),
                        "url", url == null ? "" : url,
                        "profileSummary", prepared.snapshot() + prepared.supplement())),
                AI_MAX_OUTPUT_TOKENS));
        long latencyMs = System.currentTimeMillis() - startedAt;
        OpportunityAnalysisResult result = validator.parseAndValidate(completion.content());

        // 4) Doğrulama + kalıcılaştırma + yanıt (tek transaction).
        final String finalUrl = url;
        return tx.execute(status -> persist(prepared, result, completion, latencyMs, text, contentHash, finalUrl));
    }

    /** Kullanıcının kendi, kayıtlı birleşik analizini AI çağrısı yapmadan döndürür. */
    public OpportunityResponse get(Long jobPostingId) {
        return tx.execute(status -> {
            JobPosting posting = ownedPosting(jobPostingId);
            OpportunityAnalysis stored = opportunityRepository
                    .findFirstByJobPostingIdAndOwnerIdOrderByUpdatedAtDescIdDesc(posting.getId(), currentUser.id())
                    .orElseThrow(() -> new ResourceNotFoundException("No Dashboard analysis exists for this job posting."));
            JobAnalysisResponse latest = jobAnalysisService.findLatestIfExists(posting.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("The analysis for this job posting is no longer available."));
            return assemble(posting, stored, latest, true);
        });
    }

    /** "Save Opportunity": draft'ı kalıcı ilana çevirir. Başvuru OLUŞTURMAZ. */
    public SaveResult save(Long jobPostingId) {
        return tx.execute(status -> {
            JobPosting posting = ownedPosting(jobPostingId);
            posting.setDraft(false);
            jobPostingRepository.save(posting);
            Long applicationId = applicationRepository.findByJobPostingIdOrderByCreatedAtDesc(posting.getId()).stream()
                    .findFirst().map(a -> a.getId()).orElse(null);
            return new SaveResult(posting.getId(), true, applicationId);
        });
    }

    /** "Track Application": kaydeder ve yalnızca SAVED durumlu bir başvuru kaydı açar (asla Applied değil). */
    public SaveResult track(Long jobPostingId) {
        return tx.execute(status -> {
            SaveResult saved = save(jobPostingId);
            if (saved.applicationId() != null) {
                return saved;
            }
            JobPosting posting = ownedPosting(jobPostingId);
            ApplicationSource source = posting.getUrl() != null && posting.getUrl().toLowerCase(Locale.ROOT).contains("linkedin.")
                    ? ApplicationSource.LINKEDIN : ApplicationSource.OTHER;
            var created = applicationService.create(new ApplicationRequest(
                    jobPostingId, null, null, source, null, ApplicationStatus.SAVED, null));
            return new SaveResult(jobPostingId, true, created.id());
        });
    }

    // ------------------------------------------------------------------ hazırlık

    private Prepared prepare(String contentHash, boolean force) {
        Resume master = jobAnalysisService.findMasterResume();
        String snapshot = profileSnapshotBuilder.build(master);
        String profileHash = JobAnalysisService.sha256(snapshot);

        String supplement = profileSnapshotBuilder.supplement();

        Optional<JobPosting> existing = jobPostingRepository.findByOwnerIdAndContentHash(currentUser.id(), contentHash)
                .stream().findFirst();
        if (existing.isPresent() && !force) {
            // Anahtar tüm girdileri ve sürümleri içerir: eski kurallarla üretilmiş bir sonuç burada asla eşleşmez.
            String key = jobAnalysisService.opportunityCacheKey(existing.get(), profileHash, supplement);
            Optional<JobAnalysis> analysis = jobAnalysisRepository.findByCacheKeyAndStatus(key, AnalysisStatus.SUCCESS);
            Optional<OpportunityAnalysis> stored = analysis.flatMap(a -> opportunityRepository
                    .findFirstByJobAnalysisIdAndOwnerIdOrderByIdDesc(a.getId(), currentUser.id()));
            if (stored.isPresent()) {
                analysis.get().setOutdated(false); // profil eski haline döndüyse sonuç yeniden günceldir
                return new Prepared(assembleVersion(existing.get(), stored.get(), true), snapshot, profileHash, supplement,
                        existing.get().getId());
            }
        }
        return new Prepared(null, snapshot, profileHash, supplement, existing.map(JobPosting::getId).orElse(null));
    }

    // ------------------------------------------------------------------ kalıcılaştırma

    private OpportunityResponse persist(Prepared prepared, OpportunityAnalysisResult result, AiCompletionResult completion,
            long latencyMs, String text, String contentHash, String url) {
        Resume master = jobAnalysisService.findMasterResume();
        List<String> warnings = new ArrayList<>();
        String haystack = (text + " " + (url == null ? "" : url)).toLowerCase(Locale.ROOT);

        JobPosting posting = prepared.existingPostingId() == null ? new JobPosting() : ownedPosting(prepared.existingPostingId());
        boolean isNew = posting.getId() == null;
        if (isNew) {
            posting.setOwnerId(currentUser.id());
            posting.setImportOrigin(ImportOrigin.OPPORTUNITY);
            posting.setDraft(true);
        }
        if (isNew || posting.isDraft()) { // kullanıcının kaydettiği ilanın alanlarını yeniden yazma
            applyJobFields(posting, result.job(), haystack, JobPostingContext.requirementText(text).toLowerCase(Locale.ROOT), warnings);
        }
        posting.setFullText(text);
        posting.setContentHash(contentHash);
        if (url != null && url.length() <= 500) {
            posting.setUrl(url);
        }
        posting = jobPostingRepository.save(posting);

        String cacheKey = jobAnalysisService.opportunityCacheKey(posting, prepared.profileHash(), prepared.supplement());
        var experience = jobAnalysisService.experienceFacts();
        JobAnalysisResponse compat = jobAnalysisService.storeSuccess(posting, master, prepared.profileHash(), cacheKey,
                new JobRequirementExtractionResult(result.requirements()), completion, prompt.version(),
                (requirements, analysis) -> RequirementEvidenceGuard.apply(requirements, analysis, prepared.snapshot() + prepared.supplement(), text,
                        experience, warnings));

        StoredStrategy strategy = buildStrategy(result, prepared.snapshot() + prepared.supplement(), text, compat, warnings);
        // Yeni sürüm → yeni satır (geçmiş korunur); yalnızca aynı sürümün zorlanmış tekrarı yerinde güncellenir.
        OpportunityAnalysis row = opportunityRepository
                .findFirstByJobAnalysisIdAndOwnerIdOrderByIdDesc(compat.id(), currentUser.id())
                .orElseGet(OpportunityAnalysis::new);
        row.setOwnerId(currentUser.id());
        row.setJobPostingId(posting.getId());
        row.setJobAnalysisId(compat.id());
        row.setProfileVersionHash(prepared.profileHash());
        row.setStrategyJson(writeJson(strategy));
        row.setModelUsed(completion.modelUsed());
        row.setPromptVersion(prompt.version());
        row.setRulesVersion(AnalysisRules.VERSION);
        row.setInputTokens(completion.inputTokens());
        row.setOutputTokens(completion.outputTokens());
        row.setLatencyMs(latencyMs);
        row = opportunityRepository.save(row);
        return assemble(posting, row, compat, false);
    }

    private void applyJobFields(JobPosting posting, RawJob raw, String haystack, String requirementHaystack,
            List<String> warnings) {
        RawJob job = raw == null ? new RawJob(null, null, null, null, null, null, null, null, null) : raw;
        String company = verified("Company", job.company(), haystack, warnings);
        String position = blankToNull(job.jobTitle());
        posting.setCompany(truncate(company != null ? company : OpportunityIdentity.UNKNOWN_COMPANY, 150));
        posting.setPosition(truncate(position != null ? position : OpportunityIdentity.UNKNOWN_POSITION, 150));
        posting.setSeniority(truncate(blankToNull(job.seniority()), 50));
        posting.setLocation(truncate(verified("Location", job.location(), haystack, warnings), 150));
        posting.setWorkMode(parseEnum(WorkMode.class, job.workModel()));
        posting.setEmploymentType(parseEnum(EmploymentType.class, job.employmentType()));
        posting.setExperienceRequirements(blankToNull(job.experienceRequirements()));
        List<String> tech = job.technicalRequirements() == null ? List.of() : job.technicalRequirements().stream()
                .filter(t -> t != null && !t.isBlank() && t.length() <= 100 && requirementHaystack.contains(t.toLowerCase(Locale.ROOT)))
                .distinct().limit(60).toList();
        posting.setTechnicalRequirements(TechnicalRequirementsCodec.write(tech));
        posting.setDeadline(parseDate(job.applicationDeadline()));
    }

    // ------------------------------------------------------------------ doğrulama (kanıtsız içerik atılır)

    StoredStrategy buildStrategy(OpportunityAnalysisResult result, String snapshot, String jobText,
            JobAnalysisResponse compat, List<String> warnings) {
        String snap = squash(snapshot);
        String evidencePool = snap + " " + squash(jobText);
        var raw = result.cvStrategy();
        Set<String> requirementTech = requirementTechnologies(compat);
        Long profileId = profileService.getOrCreateProfile().getId();
        var experience = jobAnalysisService.experienceFacts();
        String anyWork = squash(experience.describeWork(true));
        String professionalWork = squash(experience.describeWork(false));
        List<String> projectNames = projectRepository.findByUserProfileIdOrderByNameAsc(profileId).stream()
                .map(p -> squash(p.getName())).toList();

        List<OpportunityDtos.ExperienceHighlight> highlights = new ArrayList<>();
        List<OpportunityDtos.SkillChange> skillChanges = new ArrayList<>();
        List<OpportunityDtos.WordingExample> wording = new ArrayList<>();
        OpportunityDtos.SummaryChange summary = null;
        String currentFocus = null;
        String targetFocus = null;
        String recommendation = null;
        boolean needsTailored = false;

        if (raw != null) {
            currentFocus = blankToNull(raw.currentCvFocus());
            targetFocus = blankToNull(raw.targetFocus());
            recommendation = blankToNull(raw.recommendation());
            if (recommendation != null && mentionsUnknownTechnology(recommendation, snap, requirementTech, warnings, "CV recommendation")) {
                recommendation = null;
            }
            needsTailored = Boolean.TRUE.equals(raw.needsTailoredCv());
            for (var e : nullSafe(raw.experiencesToHighlight())) {
                if (blank(e.title()) || blank(e.evidence())) {
                    continue;
                }
                if (snap.contains(squash(e.title())) || snap.contains(squash(e.evidence()))) {
                    String reason = blankToNull(e.reason());
                    boolean isProject = projectNames.stream().anyMatch(n -> squash(e.title()).contains(n))
                            && !anyWork.contains(squash(e.title()));
                    if (reason != null && (CvClaimGuard.unsupported(reason, snap) || (isProject && CvClaimGuard.describesAsJob(reason)))) {
                        reason = null; // gerekçe desteksiz bir teknoloji/iddia içeriyor: kayıt kalır, gerekçe atılır
                        warnings.add("A reason for highlighting \"" + shorten(e.title()) + "\" contained a claim not found in your data and was removed.");
                    }
                    highlights.add(new OpportunityDtos.ExperienceHighlight(e.title().trim(), reason, e.evidence().trim()));
                } else {
                    warnings.add("A suggested CV highlight could not be matched to your records and was dropped.");
                }
            }
            for (var s : nullSafe(raw.technicalSkillsChanges())) {
                if (blank(s.skill()) || s.action() == null || !SKILL_ACTIONS.contains(s.action().toUpperCase(Locale.ROOT))) {
                    continue;
                }
                if (snap.contains(squash(s.skill()))) {
                    skillChanges.add(new OpportunityDtos.SkillChange(s.action().toUpperCase(Locale.ROOT), s.skill().trim(), blankToNull(s.rationale())));
                }
            }
            for (var w : nullSafe(raw.wordingExamples())) {
                if (blank(w.current()) || blank(w.suggested())) {
                    continue;
                }
                if (!snap.contains(squash(w.current())) || introducesUnsupportedNumbers(w.suggested(), evidencePool)
                        || inflatesClaims(w.suggested(), snap) || CvClaimGuard.addsResponsibility(w.suggested(), snap)
                        || CvClaimGuard.overstatesWork(w.suggested(), professionalWork, anyWork, snap)) {
                    warnings.add("A wording suggestion was dropped because it was not based on your CV text.");
                    continue;
                }
                wording.add(new OpportunityDtos.WordingExample(w.current().trim(), w.suggested().trim(), blankToNull(w.rationale())));
            }
            if (raw.professionalSummary() != null && !blank(raw.professionalSummary().suggested())) {
                var ps = raw.professionalSummary();
                String current = blank(ps.current()) ? null : ps.current().trim();
                if (current != null && !snap.contains(squash(current))) {
                    current = null;
                    warnings.add("The quoted current summary was not found in your CV and was omitted.");
                }
                String evidence = blankToNull(ps.evidence());
                if (introducesUnsupportedNumbers(ps.suggested(), evidencePool) || inflatesClaims(ps.suggested(), snap)
                        || CvClaimGuard.addsResponsibility(ps.suggested(), snap)
                        || CvClaimGuard.overstatesWork(ps.suggested(), professionalWork, anyWork, snap)) {
                    warnings.add("A professional summary suggestion contained figures or claims not found in your data and was dropped.");
                } else if (evidence == null || !supportedBySnapshot(evidence, snap)) {
                    warnings.add("A professional summary suggestion could not be tied to evidence in your profile and was dropped.");
                } else {
                    summary = new OpportunityDtos.SummaryChange(current, ps.suggested().trim(), blankToNull(ps.rationale()), evidence);
                }
            }
        }
        if (recommendation == null) { // temel CV stratejisi her zaman gösterilir: deterministik yedek
            List<String> matched = compat.requirements().stream()
                    .filter(r -> r.matchStatus() == RequirementMatchStatus.MET && r.category().name().equals("SKILL"))
                    .map(RequirementResponse::name).limit(6).toList();
            recommendation = matched.isEmpty()
                    ? "No requirement could be matched with evidence in your profile yet; add concrete project or work evidence before tailoring your CV."
                    : "Lead your CV with the requirements you can evidence: " + String.join(", ", matched) + ".";
            warnings.add("A detailed CV strategy was not returned; showing a basic one derived from your matched requirements.");
        }
        CvStrategy cv = new CvStrategy(currentFocus, targetFocus, needsTailored, recommendation, highlights, summary,
                skillChanges, wording);

        List<ProjectRecommendation> projects = validateProjects(nullSafe(result.projects()), requirementTech, compat, warnings);
        Set<String> gapNames = compat.requirements().stream()
                .filter(r -> (r.matchStatus() == RequirementMatchStatus.MISSING || r.matchStatus() == RequirementMatchStatus.PARTIAL)
                        && !r.coveredByAlternative())
                .map(r -> TechnologyNormalizer.normalize(r.name())).collect(Collectors.toSet());
        List<NextAction> actions = new ArrayList<>();
        for (var a : nullSafe(result.nextActions())) {
            if (blank(a.text())) {
                continue;
            }
            String type = a.type() == null ? "OTHER" : a.type().toUpperCase(Locale.ROOT);
            String priority = a.priority() == null ? "MEDIUM" : a.priority().toUpperCase(Locale.ROOT);
            type = ACTION_TYPES.contains(type) ? type : "OTHER";
            priority = PRIORITIES.contains(priority) ? priority : "MEDIUM";
            String skill = blankToNull(a.skill());
            boolean learning = type.equals("STUDY_SKILL") || type.equals("ADD_LEARNING_GOAL");
            if (learning && skill == null) {
                type = "OTHER";
                learning = false;
            }
            // Öğrenme önerisi yalnızca bu ilanın karşılanmamış gereksinimi için olabilir (kariyer geneli öneriler Dashboard'dadır).
            if (learning && (!isGapSkill(skill, gapNames) || isMetSkill(skill, compat))) {
                warnings.add("A learning suggestion for \"" + shorten(skill) + "\" was dropped: it is not an unmet requirement of this posting.");
                continue;
            }
            if (mentionsUnknownTechnology(a.text(), snap, requirementTech, warnings, "action")) {
                continue;
            }
            actions.add(new NextAction(priority, type, a.text().trim(), skill, null, false));
            if (actions.size() == 7) {
                break;
            }
        }
        String assessment = blankToNull(result.assessment());
        if (assessment != null && (mentionsUnknownTechnology(assessment, snap, requirementTech, warnings, "assessment")
                || CvClaimGuard.claimsUnheldTitle(assessment, snap))) {
            assessment = null; // arayüz deterministik karar gerekçesini gösterir
        }
        return new StoredStrategy(assessment, cv, projects, actions, List.copyOf(warnings));
    }

    /** İlan gereksinimlerinin (ad/açıklama/alıntı) katalog teknolojisi kimlikleri. */
    private static Set<String> requirementTechnologies(JobAnalysisResponse compat) {
        Set<String> ids = new java.util.HashSet<>();
        for (RequirementResponse r : compat.requirements()) {
            String text = r.name() + " " + (r.description() == null ? "" : r.description()) + " "
                    + (r.sourceEvidence() == null ? "" : r.sourceEvidence());
            TechnologyCatalog.mentionedIn(text).forEach(e -> ids.add(e.id()));
        }
        return ids;
    }

    private static boolean mentionsUnknownTechnology(String text, String snap, Set<String> requirementTech,
            List<String> warnings, String what) {
        String unknown = CvClaimGuard.unknownTechnology(text, snap, requirementTech);
        if (unknown == null) {
            return false;
        }
        warnings.add("A suggested " + what + " mentioned " + unknown + ", which is neither a requirement of this posting nor in your profile, and was dropped.");
        return true;
    }

    private static boolean isGapSkill(String skill, Set<String> gapNames) {
        String n = TechnologyNormalizer.normalize(skill);
        return gapNames.stream().anyMatch(g -> g.equals(n) || containsWords(g, n) || containsWords(n, g));
    }

    private static boolean containsWords(String text, String words) {
        return (" " + text + " ").contains(" " + words + " ");
    }

    /** Bu ilanda karşılanan (MET) bir yetkinlik öğrenme hedefi olarak önerilmez. */
    private static boolean isMetSkill(String skill, JobAnalysisResponse compat) {
        String n = TechnologyNormalizer.normalize(skill);
        return compat.requirements().stream().anyMatch(r -> r.matchStatus() == RequirementMatchStatus.MET
                && TechnologyNormalizer.normalize(r.name()).equals(n));
    }

    /** Alıntı (kanıt) profil metnindeki sözcüklerin büyük bölümünü içeriyor mu? Birebir olmasa da gerçek kayda dayanmalı. */
    static boolean supportedBySnapshot(String quote, String snapSquashed) {
        String q = squash(quote);
        if (snapSquashed.contains(q)) {
            return true;
        }
        String[] tokens = java.util.Arrays.stream(q.split("[^a-z0-9#+.]+")).filter(t -> t.length() >= 4).toArray(String[]::new);
        if (tokens.length < 2) {
            return false;
        }
        long hit = java.util.Arrays.stream(tokens).filter(snapSquashed::contains).count();
        return hit >= Math.ceil(tokens.length * 0.6);
    }

    /** Teknoloji etiketleri yalnızca projenin kayıtlı teknolojileridir; ilanla ilgili olanlar öne alınır. */
    private List<ProjectRecommendation> validateProjects(List<OpportunityAnalysisResult.RawProject> raw,
            Set<String> requirementTech, JobAnalysisResponse compat, List<String> warnings) {
        List<Project> owned = projectRepository.findByUserProfileIdOrderByNameAsc(profileService.getOrCreateProfile().getId());
        Set<String> requirementNames = compat.requirements().stream()
                .map(r -> TechnologyNormalizer.normalize(r.name())).collect(Collectors.toSet());
        List<ProjectRecommendation> out = new ArrayList<>();
        Map<Long, Integer> relevantCount = new java.util.HashMap<>();
        for (var r : raw) {
            if (blank(r.name())) {
                continue;
            }
            Optional<Project> match = owned.stream().filter(p -> p.getName().trim().equalsIgnoreCase(r.name().trim())).findFirst();
            if (match.isEmpty()) {
                warnings.add("A suggested project (\"" + shorten(r.name()) + "\") is not in your portfolio and was dropped.");
                continue;
            }
            Project p = match.get();
            if (relevantCount.containsKey(p.getId())) {
                continue;
            }
            List<String> recorded = new ArrayList<>();
            if (p.getTechStack() != null) {
                java.util.Arrays.stream(p.getTechStack().split("[,;|\\n]| / ")).map(String::trim)
                        .filter(t -> !t.isEmpty()).forEach(recorded::add);
            }
            p.getRelatedSkills().stream().map(Skill::getName).sorted().forEach(recorded::add);
            java.util.Map<String, String> tech = new java.util.LinkedHashMap<>();
            recorded.stream().filter(t -> isRelevant(t, requirementTech, requirementNames))
                    .forEach(t -> tech.putIfAbsent(squash(t), t));
            int relevant = tech.size();
            // AI'nin seçtiği diğer teknolojiler yalnızca projede AYNEN kayıtlıysa eklenir ("Java" ≠ "JavaScript").
            nullSafe(r.technologies()).stream().filter(t -> !blank(t))
                    .forEach(t -> recorded.stream().filter(x -> x.equalsIgnoreCase(t.trim())).findFirst()
                            .ifPresent(x -> tech.putIfAbsent(squash(x), x)));
            String factPool = squash((p.getResponsibilities() == null ? "" : p.getResponsibilities()) + " "
                    + (p.getDescription() == null ? "" : p.getDescription()));
            String projectPool = squash(String.join(", ", recorded)) + " " + factPool;
            List<String> contributions = nullSafe(r.contributionsToEmphasize()).stream()
                    .filter(c -> !blank(c) && sharesWord(c, factPool) && !mentionsTechnologyOutside(c, projectPool))
                    .map(String::trim).limit(4).toList();
            String relevance = blankToNull(r.relevance());
            if (relevance != null && mentionsTechnologyOutside(relevance, projectPool)) {
                relevance = null;
                warnings.add("The relevance note for \"" + shorten(p.getName())
                        + "\" mentioned a technology this project does not record and was removed.");
            }
            relevantCount.put(p.getId(), relevant);
            out.add(new ProjectRecommendation(p.getId(), p.getName(), relevance,
                    tech.values().stream().limit(8).toList(), contributions));
        }
        out.sort(Comparator.comparingInt((ProjectRecommendation x) -> relevantCount.get(x.projectId())).reversed());
        return out.stream().limit(3).toList();
    }

    private static boolean isRelevant(String technology, Set<String> requirementTech, Set<String> requirementNames) {
        return TechnologyCatalog.findForRequirementName(technology).map(e -> requirementTech.contains(e.id()))
                .orElseGet(() -> requirementNames.contains(TechnologyNormalizer.normalize(technology)));
    }

    private static boolean mentionsTechnologyOutside(String text, String projectPool) {
        return TechnologyCatalog.mentionedIn(text).stream().anyMatch(e -> !e.matches(projectPool));
    }

    // ------------------------------------------------------------------ yanıt birleştirme (AI yok)

    /** Strateji ile uyumluluk sonucu AYNI sürümden gelir. */
    private OpportunityResponse assembleVersion(JobPosting posting, OpportunityAnalysis row, boolean cached) {
        JobAnalysisResponse compat = jobAnalysisService.findOwnedById(posting.getId(), row.getJobAnalysisId())
                .orElseThrow(() -> new ResourceNotFoundException("The analysis for this job posting is no longer available."));
        return assemble(posting, row, compat, cached);
    }

    private OpportunityResponse assemble(JobPosting posting, OpportunityAnalysis row, JobAnalysisResponse compat, boolean cached) {
        StoredStrategy stored = readJson(row.getStrategyJson());

        List<NetworkMatch> matches = networkMatchService.findByCompany(posting.getCompany()).stream()
                .map(m -> new NetworkMatch(m.contactId(), m.fullName(), m.position(), m.company(), m.categories(), m.confidence()))
                .toList();
        boolean hasExact = matches.stream().anyMatch(m -> m.confidence() == Confidence.EXACT);
        NetworkIntelligence network = new NetworkIntelligence(matches,
                matches.isEmpty() ? null
                        : "You have " + (matches.size() == 1 ? "a saved connection" : matches.size() + " saved connections")
                                + " at this company. Consider asking for their view or advice before you apply — a connection does not guarantee a referral.",
                matches.isEmpty() ? "No saved connection at this company in your Network Hub."
                        : hasExact ? null : "These are possible name matches only — verify before relying on them.");

        Long profileId = profileService.getOrCreateProfile().getId();
        List<Skill> skills = skillRepository.findByUserProfileIdOrderByNameAsc(profileId);
        List<NextAction> actions = new ArrayList<>();
        for (NextAction a : stored.nextActions()) {
            boolean learning = a.type().equals("STUDY_SKILL") || a.type().equals("ADD_LEARNING_GOAL");
            if (learning && a.skill() != null && isMetSkill(a.skill(), compat)) {
                continue; // eski kayıtlar için de geçerli
            }
            Optional<Skill> own = a.skill() == null ? Optional.empty()
                    : skills.stream().filter(s -> s.getName().equalsIgnoreCase(a.skill())).findFirst();
            String text = a.text();
            if (learning && own.isPresent() && own.get().getCurrentLevel() >= 3) { // ileri düzey gelişim: seviye + hedef + gerekçe
                int level = own.get().getCurrentLevel();
                text += " (Your level: " + level + "/5; suggested target: " + Math.min(5, level + 1)
                        + "/5, because this posting is not yet fully covered.)";
            }
            actions.add(new NextAction(a.priority(), a.type(), text, a.skill(), null,
                    own.map(Skill::isLearningGoalActive).orElse(false)));
        }
        if (!matches.isEmpty()) {
            NetworkMatch first = matches.get(0);
            actions.add(0, new NextAction("HIGH", "CONTACT_NETWORK",
                    "Reach out to " + first.fullName() + (first.company() == null ? "" : " at " + first.company())
                            + " for their view before applying" + (first.confidence() == Confidence.POSSIBLE ? " (verify it is the same company)." : "."),
                    null, first.contactId(), false));
        }
        // Zorunlu ama karşılanmayan yetkinlikler için, AI aksiyonlarında yoksa deterministik öğrenme hedefi önerisi.
        // "A OR B" gereksinimlerinde başka bir alternatif karşılıyorsa ve kullanıcı zaten biliyorsa (seviye ≥ 3) hedef önerilmez.
        compat.requirements().stream()
                .filter(r -> r.importance() == RequirementImportance.MANDATORY && r.category().name().equals("SKILL")
                        && (r.matchStatus() == RequirementMatchStatus.MISSING || r.matchStatus() == RequirementMatchStatus.PARTIAL)
                        && !r.coveredByAlternative()
                        && skills.stream().noneMatch(sk -> sk.getName().equalsIgnoreCase(r.name())
                                && sk.getCurrentLevel() >= 3))
                .limit(2)
                .forEach(r -> {
                    boolean covered = actions.stream().anyMatch(a -> a.skill() != null && a.skill().equalsIgnoreCase(r.name()));
                    if (!covered) {
                        boolean goal = skills.stream().anyMatch(s -> s.getName().equalsIgnoreCase(r.name()) && s.isLearningGoalActive());
                        actions.add(new NextAction("MEDIUM", "ADD_LEARNING_GOAL",
                                "Add " + r.name() + " to your learning goals — it is a mandatory requirement you do not fully cover yet.",
                                r.name(), null, goal));
                    }
                });
        actions.sort(Comparator.comparingInt(a -> priorityRank(a.priority())));

        boolean tracked = !applicationRepository.findByJobPostingIdOrderByCreatedAtDesc(posting.getId()).isEmpty();
        boolean rulesOutdated = !prompt.version().equals(row.getPromptVersion()) || !AnalysisRules.VERSION.equals(row.getRulesVersion());
        Meta meta = new Meta(cached, row.getModelUsed(), row.getPromptVersion(), row.getInputTokens(), row.getOutputTokens(),
                cached ? null : row.getLatencyMs(), row.getUpdatedAt(), compat.outdated(), rulesOutdated);
        return new OpportunityResponse(
                new JobSummary(posting.getId(), posting.getCompany(), posting.getPosition(), posting.getSeniority(),
                        posting.getLocation(), posting.getWorkMode() == null ? null : posting.getWorkMode().name(),
                        posting.getUrl(), posting.getDeadline()),
                !posting.isDraft(), tracked, DecisionSummaryBuilder.build(compat,
                        jobAnalysisService.experienceFacts().years(ExperienceFacts.internshipsAccepted(posting.getFullText())),
                        posting.getFullText()), compat, stored.assessment(), stored.cvStrategy(), stored.projects(), network,
                actions, stored.warnings(), meta,
                "This analysis compares your saved profile with the job text. It is not a hiring prediction and does not "
                        + "guarantee an interview, offer or referral.");
    }

    // ------------------------------------------------------------------ yardımcılar

    private JobPosting ownedPosting(Long id) {
        return jobPostingRepository.findByIdAndOwnerId(id, currentUser.id())
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found: " + id));
    }

    private String verified(String label, String value, String haystack, List<String> warnings) {
        String v = blankToNull(value);
        if (v == null) {
            return null;
        }
        if (haystack.contains(v.toLowerCase(Locale.ROOT))) {
            return v;
        }
        warnings.add(label + " \"" + shorten(v) + "\" was not found in the posting text and was left empty.");
        return null;
    }

    /** Desteksiz niteleyici/unvan/mimari/teknoloji iddiası mı? Ayrıntı: {@link CvClaimGuard}. */
    static boolean inflatesClaims(String suggested, String snapshotSquashed) {
        return CvClaimGuard.unsupported(suggested, snapshotSquashed);
    }

    static boolean introducesUnsupportedNumbers(String suggested, String evidencePoolSquashed) {
        Matcher m = NUMBER.matcher(suggested);
        while (m.find()) {
            if (!evidencePoolSquashed.contains(m.group())) {
                return true;
            }
        }
        return false;
    }

    private static boolean sharesWord(String claim, String poolSquashed) {
        for (String token : squash(claim).split("[^a-z0-9#+.]+")) {
            if (token.length() >= 4 && poolSquashed.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private static String squash(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    private static String cleanText(String s) {
        return s.replaceAll("[\\p{Cntrl}&&[^\\n\\t]]", " ").replaceAll("[ \\t]{2,}", " ").trim();
    }

    private static <T> List<T> nullSafe(List<T> l) {
        return l == null ? List.of() : l.stream().filter(java.util.Objects::nonNull).toList();
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static String blankToNull(String s) {
        return blank(s) ? null : s.trim();
    }

    private static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }

    private static String shorten(String s) {
        return s.length() > 60 ? s.substring(0, 57) + "..." : s;
    }

    private static int priorityRank(String p) {
        return switch (p) {
            case "HIGH" -> 0;
            case "MEDIUM" -> 1;
            default -> 2;
        };
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String value) {
        if (value == null) {
            return null;
        }
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static LocalDate parseDate(String value) {
        if (value == null) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private String writeJson(StoredStrategy strategy) {
        try {
            return objectMapper.writeValueAsString(strategy);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not serialize the analysis", ex);
        }
    }

    private StoredStrategy readJson(String json) {
        try {
            return objectMapper.readValue(json, StoredStrategy.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Stored analysis is unreadable", ex);
        }
    }

    @SuppressWarnings("unused")
    private static String host(String url) {
        try {
            return URI.create(url).getHost();
        } catch (RuntimeException ex) {
            return null;
        }
    }
}
