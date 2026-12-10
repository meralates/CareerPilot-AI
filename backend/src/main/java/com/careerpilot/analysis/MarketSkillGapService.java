package com.careerpilot.analysis;

import com.careerpilot.analysis.dto.SkillGapResponse;
import com.careerpilot.analysis.dto.SkillGapResponse.Coverage;
import com.careerpilot.analysis.dto.SkillGapResponse.GroupComparison;
import com.careerpilot.analysis.dto.SkillGapResponse.SkillDemand;
import com.careerpilot.analysis.dto.SkillGapResponse.TargetRoleCompatibility;
import com.careerpilot.job.JobPosting;
import com.careerpilot.profile.ProfileService;
import com.careerpilot.profile.Skill;
import com.careerpilot.profile.SkillRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Kişisel yetkinlik açığı analizi. AI çağrısı YAPMAZ; frekanslar ortak {@link AnalysisScope} (güncel, benzersiz,
 * kaydedilmiş veya kaydedilmemiş analizler) ve {@link SkillDemandAggregator} üzerinden deterministik hesaplanır.
 *
 * <p>Sınıflandırma (ilan başına eşleşme sayılarından): MATCHED = hiç eksik/kısmi yok ve en az bir "met";
 * MISSING = yalnızca "missing" var; PARTIAL = kısmi var veya hem met hem missing var; aksi halde UNVERIFIED.
 * Öncelik puanı yalnızca açık olan (MISSING/PARTIAL) yetkinliklerde: zorunlu×3 + tercih edilen×2 + belirtilmemiş×1.
 */
@Service
public class MarketSkillGapService {

    private static final int MAX_SKILLS = 40;
    private static final int MAX_PRIORITIES = 10;
    private static final int MIN_RELIABLE_JOBS = 3;

    private final AnalysisScope analysisScope;
    private final SkillRepository skillRepository;
    private final ProfileService profileService;

    public MarketSkillGapService(AnalysisScope analysisScope, SkillRepository skillRepository, ProfileService profileService) {
        this.analysisScope = analysisScope;
        this.skillRepository = skillRepository;
        this.profileService = profileService;
    }

    // readOnly=true YAPILAMAZ: kapsam, outdated bayrağını tazelerken yazabilir (bkz. CHALLENGES #13).
    @Transactional
    public SkillGapResponse analyze(String role, String seniority) {
        AnalysisScope.Result data = analysisScope.load();
        Predicate<JobPosting> filter = j -> (role == null || role.isBlank()
                        || j.getPosition().toLowerCase(Locale.ROOT).contains(role.trim().toLowerCase(Locale.ROOT)))
                && (seniority == null || seniority.isBlank() || seniority.equals(j.getSeniority()));
        List<AnalysisScope.Entry> current = data.current().stream().filter(e -> filter.test(e.posting())).toList();
        List<AnalysisScope.Entry> outdated = data.outdated().stream().filter(e -> filter.test(e.posting())).toList();
        List<JobPosting> saved = data.postings().stream().filter(j -> !j.isDraft()).filter(filter).toList();
        List<JobPosting> notAnalyzed = saved.stream().filter(j -> !data.analyzedPostingIds().contains(j.getId())).toList();

        // Pozisyon/kıdem karşılaştırmaları: her fırsat bir kez + hiç analiz edilmemiş kayıtlı ilanlar.
        List<JobPosting> jobs = new ArrayList<>();
        current.forEach(e -> jobs.add(e.posting()));
        outdated.forEach(e -> jobs.add(e.posting()));
        jobs.addAll(notAnalyzed);
        Map<Long, BigDecimal> scoreByJob = new LinkedHashMap<>();
        current.forEach(e -> scoreByJob.put(e.posting().getId(), e.analysis().technicalScore()));

        int analyzed = current.size();
        int scoped = analyzed + outdated.size() + notAnalyzed.size();
        Coverage coverage = new Coverage(saved.size(), analyzed, notAnalyzed.size(), outdated.size(),
                (int) current.stream().filter(e -> !e.saved()).count(),
                scoped == 0 ? null : BigDecimal.valueOf(analyzed * 100L).divide(BigDecimal.valueOf(scoped), 2, RoundingMode.HALF_UP),
                "Your current, unique AI job analyses in CareerPilot, saved or not (not a market-wide survey)");

        List<Skill> inventory = skillRepository.findByUserProfileIdOrderByNameAsc(profileService.getOrCreateProfile().getId());
        Map<String, Skill> inventoryByName = new LinkedHashMap<>();
        for (Skill s : inventory) {
            inventoryByName.putIfAbsent(TechnologyNormalizer.normalize(s.getName()), s);
        }

        List<SkillDemand> skills = SkillDemandAggregator.skills(current.stream().map(AnalysisScope.Entry::analysis).toList())
                .entrySet().stream()
                .map(e -> toDemand(e.getValue(), analyzed, inventoryByName.get(e.getKey())))
                .sorted(Comparator.comparingInt(SkillDemand::occurrenceCount).reversed().thenComparing(SkillDemand::name))
                .limit(MAX_SKILLS)
                .toList();
        List<SkillDemand> priorities = skills.stream()
                .filter(s -> s.priorityScore() > 0 && (s.userLevel() == null || s.userLevel() < 4))
                .sorted(Comparator.comparingInt(SkillDemand::priorityScore).reversed()
                        .thenComparing(Comparator.comparingInt(SkillDemand::occurrenceCount).reversed())
                        .thenComparing(SkillDemand::name))
                .limit(MAX_PRIORITIES).toList();

        String note = analyzed == 0
                ? "No current job analyses yet. Analyze job postings with the AI Job Analyzer on the Dashboard."
                : analyzed < MIN_RELIABLE_JOBS
                        ? "Only " + analyzed + " analyzed job posting(s): treat these frequencies as anecdotal, not a trend."
                        : null;
        if (!outdated.isEmpty()) {
            note = (note == null ? "" : note + " ") + outdated.size()
                    + " analysis(es) need re-analysis (your profile or the posting changed) and are not counted.";
        }

        return new SkillGapResponse(coverage, skills, priorities, targetRole(jobs, scoreByJob),
                groupBy(jobs, scoreByJob, j -> j.getPosition().trim().toLowerCase(Locale.ROOT), true),
                groupBy(jobs, scoreByJob, j -> j.getSeniority() == null || j.getSeniority().isBlank() ? "Not specified" : j.getSeniority().trim(), false),
                analyzed < MIN_RELIABLE_JOBS, note,
                "Frequencies come only from the job postings you analyzed. They are not a market-wide survey, "
                        + "and a missing skill here is not a verdict on your overall suitability.");
    }

    private SkillDemand toDemand(SkillDemandAggregator.Agg a, int analyzed, Skill own) {
        String classification;
        if (a.missing == 0 && a.partial == 0 && a.met > 0) {
            classification = "MATCHED";
        } else if (a.met == 0 && a.partial == 0 && a.missing > 0) {
            classification = "MISSING";
        } else if (a.partial > 0 || (a.met > 0 && a.missing > 0)) {
            classification = "PARTIAL";
        } else {
            classification = "UNVERIFIED";
        }
        boolean gap = classification.equals("MISSING") || classification.equals("PARTIAL");
        int score = gap ? a.mandatory * 3 + a.preferred * 2 + a.unspecified : 0;
        BigDecimal frequency = analyzed == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(a.jobCount * 100L).divide(BigDecimal.valueOf(analyzed), 1, RoundingMode.HALF_UP);
        return new SkillDemand(a.name, a.jobCount, frequency, a.mandatory, a.preferred, a.unspecified, a.met, a.partial,
                a.missing, a.unverified, classification, own == null ? null : own.getCurrentLevel(),
                own == null ? null : own.getId(), own != null, own != null && own.isLearningGoalActive(), score);
    }

    private TargetRoleCompatibility targetRole(List<JobPosting> jobs, Map<Long, BigDecimal> scoreByJob) {
        String target = profileService.getOrCreateProfile().getTargetPosition();
        if (target == null || target.isBlank()) {
            return new TargetRoleCompatibility(null, 0, 0, null, "Set a target position in your profile to see role compatibility.");
        }
        List<String> tokens = java.util.Arrays.stream(target.toLowerCase(Locale.ROOT).split("[^a-z0-9+#.]+"))
                .filter(t -> t.length() >= 3).toList();
        List<JobPosting> matching = jobs.stream()
                .filter(j -> tokens.stream().allMatch(t -> j.getPosition().toLowerCase(Locale.ROOT).contains(t))).toList();
        List<BigDecimal> scores = matching.stream().map(j -> scoreByJob.get(j.getId())).filter(java.util.Objects::nonNull).toList();
        return new TargetRoleCompatibility(target, matching.size(), scores.size(), average(scores),
                scores.isEmpty() ? "No analyzed postings match this target role yet." : null);
    }

    private List<GroupComparison> groupBy(List<JobPosting> jobs, Map<Long, BigDecimal> scoreByJob,
            java.util.function.Function<JobPosting, String> key, boolean limit) {
        Map<String, List<JobPosting>> groups = new LinkedHashMap<>();
        for (JobPosting j : jobs) {
            groups.computeIfAbsent(key.apply(j), k -> new ArrayList<>()).add(j);
        }
        List<GroupComparison> result = groups.entrySet().stream().map(e -> {
            List<BigDecimal> scores = e.getValue().stream().map(j -> scoreByJob.get(j.getId())).filter(java.util.Objects::nonNull).toList();
            return new GroupComparison(e.getKey(), e.getValue().size(), scores.size(), average(scores));
        }).sorted(Comparator.comparingInt(GroupComparison::jobCount).reversed().thenComparing(GroupComparison::label)).toList();
        return limit ? result.stream().limit(10).toList() : result;
    }

    private BigDecimal average(List<BigDecimal> values) {
        if (values.isEmpty()) {
            return null;
        }
        return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(values.size()), 1, RoundingMode.HALF_UP);
    }
}
