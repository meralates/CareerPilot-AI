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
import com.careerpilot.analysis.AnalysisStatus;
import com.careerpilot.analysis.JobAnalysisRepository;
import com.careerpilot.analysis.JobAnalysisService;
import com.careerpilot.analysis.ProfileSnapshotBuilder;
import com.careerpilot.analysis.RequirementImportance;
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

    public OpportunityAnalysisService(JobPageFetcher fetcher, JobAnalysisService jobAnalysisService,
            ProfileSnapshotBuilder profileSnapshotBuilder, ProfileService profileService,
            OpenRouterClient openRouterClient, OpenRouterProperties properties, OpportunityAnalysisPromptV1 prompt,
            OpportunityAnalysisValidator validator, JobPostingRepository jobPostingRepository,
            JobAnalysisRepository jobAnalysisRepository, OpportunityAnalysisRepository opportunityRepository,
            ProjectRepository projectRepository, SkillRepository skillRepository,
            ApplicationRepository applicationRepository, ApplicationService applicationService,
            NetworkCompanyMatchService networkMatchService, CurrentUser currentUser, ObjectMapper objectMapper,
            PlatformTransactionManager transactionManager) {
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
    private record Prepared(OpportunityResponse cached, String snapshot, String profileHash, Long existingPostingId) {
    }

    public OpportunityResponse analyze(AnalyzeRequest request) {
        String url = blankToNull(request.url());
        String pasted = blankToNull(request.text());
        if (url == null && pasted == null) {
            throw new BadRequestException("Paste a job posting link or the job description text.");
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

        // 2) Önbellek: aynı kullanıcı + aynı ilan metni + aynı profil sürümü → AI çağrısı yok.
        Prepared prepared = tx.execute(status -> prepare(contentHash, request.forced()));
        if (prepared.cached() != null) {
            return prepared.cached();
        }

        // 3) Tek AI çağrısı (transaction dışı).
        long startedAt = System.currentTimeMillis();
        AiCompletionResult completion = openRouterClient.complete(new AiCompletionRequest(
                "opportunity-analysis", prompt.id(), prompt.version(), prompt.renderSystemPrompt(),
                prompt.renderUserPrompt(Map.of(
                        "jobPostingText", PiiRedactor.redact(text),
                        "url", url == null ? "" : url,
                        "profileSummary", prepared.snapshot())),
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
            OpportunityAnalysis stored = opportunityRepository.findByJobPostingIdAndOwnerId(posting.getId(), currentUser.id())
                    .orElseThrow(() -> new ResourceNotFoundException("No Dashboard analysis exists for this job posting."));
            return assemble(posting, stored, true);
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

        Optional<JobPosting> existing = jobPostingRepository.findByOwnerIdAndContentHash(currentUser.id(), contentHash)
                .stream().findFirst();
        if (existing.isPresent() && !force) {
            Optional<OpportunityAnalysis> stored = opportunityRepository
                    .findByJobPostingIdAndOwnerId(existing.get().getId(), currentUser.id());
            if (stored.isPresent() && profileHash.equals(stored.get().getProfileVersionHash())
                    && jobAnalysisRepository.findById(stored.get().getJobAnalysisId())
                            .filter(a -> a.getStatus() == AnalysisStatus.SUCCESS).isPresent()) {
                return new Prepared(assemble(existing.get(), stored.get(), true), snapshot, profileHash, existing.get().getId());
            }
        }
        return new Prepared(null, snapshot, profileHash, existing.map(JobPosting::getId).orElse(null));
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
            applyJobFields(posting, result.job(), haystack, warnings);
        }
        posting.setFullText(text);
        posting.setContentHash(contentHash);
        if (url != null && url.length() <= 500) {
            posting.setUrl(url);
        }
        posting = jobPostingRepository.save(posting);

        String cacheKey = jobAnalysisService.analysisCacheKey(posting, prepared.profileHash());
        JobAnalysisResponse compat = jobAnalysisService.storeSuccess(posting, master, prepared.profileHash(), cacheKey,
                new JobRequirementExtractionResult(result.requirements()), completion, prompt.version());

        StoredStrategy strategy = buildStrategy(result, prepared.snapshot(), text, compat, warnings);
        OpportunityAnalysis row = opportunityRepository.findByJobPostingIdAndOwnerId(posting.getId(), currentUser.id())
                .orElseGet(OpportunityAnalysis::new);
        row.setOwnerId(currentUser.id());
        row.setJobPostingId(posting.getId());
        row.setJobAnalysisId(compat.id());
        row.setProfileVersionHash(prepared.profileHash());
        row.setStrategyJson(writeJson(strategy));
        row.setModelUsed(completion.modelUsed());
        row.setPromptVersion(prompt.version());
        row.setInputTokens(completion.inputTokens());
        row.setOutputTokens(completion.outputTokens());
        row.setLatencyMs(latencyMs);
        row = opportunityRepository.save(row);
        return assemble(posting, row, false);
    }

    private void applyJobFields(JobPosting posting, RawJob raw, String haystack, List<String> warnings) {
        RawJob job = raw == null ? new RawJob(null, null, null, null, null, null, null, null, null) : raw;
        String company = verified("Company", job.company(), haystack, warnings);
        String position = blankToNull(job.jobTitle());
        posting.setCompany(truncate(company != null ? company : "Company not stated", 150));
        posting.setPosition(truncate(position != null ? position : "Position not stated", 150));
        posting.setSeniority(truncate(blankToNull(job.seniority()), 50));
        posting.setLocation(truncate(verified("Location", job.location(), haystack, warnings), 150));
        posting.setWorkMode(parseEnum(WorkMode.class, job.workModel()));
        posting.setEmploymentType(parseEnum(EmploymentType.class, job.employmentType()));
        posting.setExperienceRequirements(blankToNull(job.experienceRequirements()));
        List<String> tech = job.technicalRequirements() == null ? List.of() : job.technicalRequirements().stream()
                .filter(t -> t != null && !t.isBlank() && t.length() <= 100 && haystack.contains(t.toLowerCase(Locale.ROOT)))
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
            needsTailored = Boolean.TRUE.equals(raw.needsTailoredCv());
            for (var e : nullSafe(raw.experiencesToHighlight())) {
                if (blank(e.title()) || blank(e.evidence())) {
                    continue;
                }
                if (snap.contains(squash(e.title())) || snap.contains(squash(e.evidence()))) {
                    highlights.add(new OpportunityDtos.ExperienceHighlight(e.title().trim(), blankToNull(e.reason()), e.evidence().trim()));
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
                        || inflatesClaims(w.suggested(), snap)) {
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
                if (introducesUnsupportedNumbers(ps.suggested(), evidencePool) || inflatesClaims(ps.suggested(), snap)) {
                    warnings.add("A professional summary suggestion contained figures or claims not found in your data and was dropped.");
                } else {
                    summary = new OpportunityDtos.SummaryChange(current, ps.suggested().trim(), blankToNull(ps.rationale()));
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

        List<ProjectRecommendation> projects = validateProjects(nullSafe(result.projects()), warnings);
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
            if ((type.equals("STUDY_SKILL") || type.equals("ADD_LEARNING_GOAL")) && skill == null) {
                type = "OTHER";
            }
            actions.add(new NextAction(priority, type, a.text().trim(), skill, null, false));
            if (actions.size() == 7) {
                break;
            }
        }
        return new StoredStrategy(blankToNull(result.assessment()), cv, projects, actions, List.copyOf(warnings));
    }

    private List<ProjectRecommendation> validateProjects(List<OpportunityAnalysisResult.RawProject> raw, List<String> warnings) {
        List<Project> owned = projectRepository.findByUserProfileIdOrderByNameAsc(profileService.getOrCreateProfile().getId());
        List<ProjectRecommendation> out = new ArrayList<>();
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
            String techPool = squash((p.getTechStack() == null ? "" : p.getTechStack()) + " "
                    + p.getRelatedSkills().stream().map(Skill::getName).reduce("", (a, b) -> a + " " + b));
            String factPool = squash((p.getResponsibilities() == null ? "" : p.getResponsibilities()) + " "
                    + (p.getDescription() == null ? "" : p.getDescription()));
            List<String> tech = nullSafe(r.technologies()).stream()
                    .filter(t -> !blank(t) && techPool.contains(squash(t))).map(String::trim).distinct().limit(8).toList();
            List<String> contributions = nullSafe(r.contributionsToEmphasize()).stream()
                    .filter(c -> !blank(c) && sharesWord(c, factPool)).map(String::trim).limit(4).toList();
            out.add(new ProjectRecommendation(p.getId(), p.getName(), blankToNull(r.relevance()), tech, contributions));
            if (out.size() == 3) {
                break;
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ yanıt birleştirme (AI yok)

    private OpportunityResponse assemble(JobPosting posting, OpportunityAnalysis row, boolean cached) {
        StoredStrategy stored = readJson(row.getStrategyJson());
        JobAnalysisResponse compat = jobAnalysisService.findLatestIfExists(posting.getId())
                .orElseThrow(() -> new ResourceNotFoundException("The analysis for this job posting is no longer available."));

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
            boolean goal = a.skill() != null && skills.stream()
                    .anyMatch(s -> s.getName().equalsIgnoreCase(a.skill()) && s.isLearningGoalActive());
            actions.add(new NextAction(a.priority(), a.type(), a.text(), a.skill(), null, goal));
        }
        if (!matches.isEmpty()) {
            NetworkMatch first = matches.get(0);
            actions.add(0, new NextAction("HIGH", "CONTACT_NETWORK",
                    "Reach out to " + first.fullName() + (first.company() == null ? "" : " at " + first.company())
                            + " for their view before applying" + (first.confidence() == Confidence.POSSIBLE ? " (verify it is the same company)." : "."),
                    null, first.contactId(), false));
        }
        // Zorunlu ama karşılanmayan yetkinlikler için, AI aksiyonlarında yoksa deterministik öğrenme hedefi önerisi.
        compat.requirements().stream()
                .filter(r -> r.importance() == RequirementImportance.MANDATORY && r.category().name().equals("SKILL")
                        && (r.matchStatus() == RequirementMatchStatus.MISSING || r.matchStatus() == RequirementMatchStatus.PARTIAL))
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
        Meta meta = new Meta(cached, row.getModelUsed(), row.getPromptVersion(), row.getInputTokens(), row.getOutputTokens(),
                cached ? null : row.getLatencyMs(), row.getUpdatedAt(), compat.outdated());
        return new OpportunityResponse(
                new JobSummary(posting.getId(), posting.getCompany(), posting.getPosition(), posting.getSeniority(),
                        posting.getLocation(), posting.getWorkMode() == null ? null : posting.getWorkMode().name(),
                        posting.getUrl(), posting.getDeadline()),
                !posting.isDraft(), tracked, compat, stored.assessment(), stored.cvStrategy(), stored.projects(), network,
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

    /** Kanıtsız şişirme yapan niteleyiciler: yalnızca profil kayıtlarında GEÇİYORSA kabul edilir. */
    private static final List<String> INFLATING_TERMS = List.of("high-scale", "large-scale", "highly scalable",
            "proven track record", "extensive", "expert", "proficient", "world-class", "high-performance",
            "cutting-edge", "seasoned", "exceptional", "deep expertise", "industry-leading");

    static boolean inflatesClaims(String suggested, String snapshotSquashed) {
        String text = suggested.toLowerCase(Locale.ROOT);
        for (String term : INFLATING_TERMS) {
            if (text.contains(term) && !snapshotSquashed.contains(squash(term))) {
                return true;
            }
        }
        return false;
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
