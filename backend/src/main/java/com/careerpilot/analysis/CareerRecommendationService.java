package com.careerpilot.analysis;

import com.careerpilot.analysis.dto.CareerRecommendationsResponse;
import com.careerpilot.analysis.dto.CareerRecommendationsResponse.ExampleJob;
import com.careerpilot.analysis.dto.CareerRecommendationsResponse.LearningPriority;
import com.careerpilot.analysis.dto.CareerRecommendationsResponse.Scope;
import com.careerpilot.analysis.dto.CareerRecommendationsResponse.SkillFrequency;
import com.careerpilot.analysis.dto.CareerRecommendationsResponse.TargetRole;
import com.careerpilot.analysis.dto.CareerRecommendationsResponse.UnmetRequirement;
import com.careerpilot.analysis.dto.JobAnalysisResponse;
import com.careerpilot.analysis.dto.RequirementResponse;
import com.careerpilot.job.JobPosting;
import com.careerpilot.job.JobPostingRepository;
import com.careerpilot.profile.ProfileService;
import com.careerpilot.profile.Skill;
import com.careerpilot.profile.SkillRepository;
import com.careerpilot.profile.UserProfile;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import com.careerpilot.analysis.SkillDemandAggregator.Agg;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dashboard "Personalized Career Recommendations" (Sprint 7). Kullanıcının GEÇMİŞ başarılı ilan analizlerinden
 * (kayıtlı olsun olmasın) deterministik öneriler çıkarır — <b>AI çağrısı yoktur</b>, kullanıcı ilan seçmez.
 *
 * <p>Kurallar: (1) aynı ilan (şirket+pozisyon+lokasyon) yalnızca bir kez sayılır, en yeni analiz kullanılır;
 * (2) güncel olmayan (outdated) analizler dışlanır ve sayısı açıkça söylenir; (3) en az {@value #MIN_ANALYSES}
 * güncel benzersiz analiz yoksa öğrenme önceliği ÜRETİLMEZ; (4) envanterde olmayan yetkinliğin seviyesi
 * {@code null}'dır (0 sayılmaz); (5) sonuçlar piyasa geneli değil, kullanıcının kendi analizleridir.
 */
@Service
public class CareerRecommendationService {

    static final int MIN_ANALYSES = 3;
    private static final int MIN_GAP_OCCURRENCES = 2;
    private static final int MAX_PRIORITIES = 5;

    private final JobPostingRepository jobPostingRepository;
    private final AnalysisScope analysisScope;
    private final SkillRepository skillRepository;
    private final ProfileService profileService;

    public CareerRecommendationService(JobPostingRepository jobPostingRepository, AnalysisScope analysisScope,
            SkillRepository skillRepository, ProfileService profileService) {
        this.jobPostingRepository = jobPostingRepository;
        this.analysisScope = analysisScope;
        this.skillRepository = skillRepository;
        this.profileService = profileService;
    }

    // readOnly=true YAPILAMAZ: kapsam, outdated bayrağını tazelerken yazabilir (bkz. CHALLENGES #13).
    @Transactional
    public CareerRecommendationsResponse recommendations() {
        AnalysisScope.Result data = analysisScope.load();
        Map<String, JobAnalysisResponse> uniqueCurrent = new LinkedHashMap<>();
        data.current().forEach(e -> uniqueCurrent.put(OpportunityIdentity.key(e.posting()), e.analysis()));
        int outdatedExcluded = data.outdated().size();
        int current = uniqueCurrent.size();
        boolean sufficient = current >= MIN_ANALYSES;
        Scope scope = new Scope(data.postings().size(), current + outdatedExcluded, current, outdatedExcluded,
                data.duplicatesIgnored(), MIN_ANALYSES, sufficient, scopeNote(current, outdatedExcluded));

        UserProfile profile = profileService.getOrCreateProfile();
        Map<String, Skill> inventory = new LinkedHashMap<>();
        for (Skill s : skillRepository.findByUserProfileIdOrderByNameAsc(profile.getId())) {
            inventory.putIfAbsent(TechnologyNormalizer.normalize(s.getName()), s);
        }

        Map<String, Agg> skills = SkillDemandAggregator.skills(uniqueCurrent.values());
        Map<String, Agg> unmet = new LinkedHashMap<>();
        for (JobAnalysisResponse analysis : uniqueCurrent.values()) {
            Map<String, RequirementResponse> perPostingUnmet = new LinkedHashMap<>();
            for (RequirementResponse r : analysis.requirements()) {
                String normalized = TechnologyNormalizer.normalize(r.name());
                if (!normalized.isEmpty() && !r.coveredByAlternative()
                        && r.importance() == RequirementImportance.MANDATORY && SkillDemandAggregator.GAP.contains(r.matchStatus())) {
                    perPostingUnmet.putIfAbsent(r.category() + "|" + normalized, r);
                }
            }
            perPostingUnmet.forEach((k, r) -> unmet.computeIfAbsent(k, x -> new Agg(r.name(), r.category())).add(r));
        }

        List<SkillFrequency> frequent = skills.entrySet().stream()
                .map(e -> toFrequency(e.getValue(), inventory.get(e.getKey()), current))
                .sorted(Comparator.comparingInt(SkillFrequency::jobCount).reversed().thenComparing(SkillFrequency::name))
                .limit(10).toList();
        List<SkillFrequency> recurringGaps = skills.entrySet().stream()
                .map(e -> toFrequency(e.getValue(), inventory.get(e.getKey()), current))
                .filter(f -> f.gapCount() >= MIN_GAP_OCCURRENCES)
                .sorted(Comparator.comparingInt(SkillFrequency::mandatoryGapCount).reversed()
                        .thenComparing(Comparator.comparingInt(SkillFrequency::gapCount).reversed())
                        .thenComparing(SkillFrequency::name))
                .limit(8).toList();
        List<UnmetRequirement> frequentlyUnmet = unmet.values().stream()
                .filter(a -> a.jobCount >= MIN_GAP_OCCURRENCES)
                .sorted(Comparator.comparingInt((Agg a) -> a.jobCount).reversed().thenComparing(a -> a.name))
                .limit(6)
                .map(a -> new UnmetRequirement(a.name, a.category == null ? null : a.category.name(), a.jobCount, current))
                .toList();

        // Öğrenme önceliği yalnızca yeterli güncel veri varsa ve seviye zaten yüksek değilse.
        List<LearningPriority> priorities = !sufficient ? List.of() : recurringGaps.stream()
                .filter(f -> f.userLevel() == null || f.userLevel() < 4)
                .limit(MAX_PRIORITIES)
                .map(f -> new LearningPriority(f.name(), f.skillId(), f.userLevel(), f.learningGoal(), f.jobCount(), current,
                        f.mandatoryCount(), rationale(f, current)))
                .toList();

        return new CareerRecommendationsResponse(scope, frequent, recurringGaps, frequentlyUnmet, priorities,
                targetRoles(profile.getTargetPosition(), uniqueCurrent),
                "Based only on the job postings you analyzed in CareerPilot (not a survey of the whole job market). "
                        + "Skill levels are your own ratings; an unrated skill is shown as unrated, not as zero.");
    }

    private static String scopeNote(int current, int outdatedExcluded) {
        StringBuilder note = new StringBuilder();
        if (current == 0) {
            note.append("No current analyzed job postings yet. Analyze a few job postings from the Job Analyzer to see recommendations.");
        } else if (current < MIN_ANALYSES) {
            note.append("Only ").append(current).append(" current analysis(es): at least ").append(MIN_ANALYSES)
                    .append(" are needed before learning priorities are suggested.");
        }
        if (outdatedExcluded > 0) {
            if (!note.isEmpty()) {
                note.append(' ');
            }
            note.append(outdatedExcluded).append(" analysis(es) are outdated (your profile changed) and were excluded — re-analyze them to include them.");
        }
        return note.isEmpty() ? null : note.toString();
    }

    private static String rationale(SkillFrequency f, int analyzed) {
        String level = f.userLevel() == null ? "You have not rated this skill yet."
                : "Your current level is " + f.userLevel() + "/5.";
        String mandatory = f.mandatoryCount() > 0 ? " (required in " + f.mandatoryCount() + ")" : "";
        if (f.userLevel() != null && f.userLevel() >= 3) {
            level += " Suggested target: " + Math.min(5, f.userLevel() + 1) + "/5.";
        }
        return f.name() + " appears in " + f.jobCount() + " of your " + analyzed + " analyzed job postings" + mandatory + ". "
                + level + " It is still a gap in " + f.gapCount() + " of them.";
    }

    private static SkillFrequency toFrequency(Agg a, Skill own, int analyzed) {
        BigDecimal percent = analyzed == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(a.jobCount * 100L).divide(BigDecimal.valueOf(analyzed), 1, RoundingMode.HALF_UP);
        return new SkillFrequency(a.name, a.jobCount, percent, a.mandatory, a.gap(), a.mandatoryGap, a.met, a.partial, a.missing,
                a.unverified, own == null ? null : own.getCurrentLevel(), own == null ? null : own.getId(),
                own != null && own.isLearningGoalActive());
    }

    private List<TargetRole> targetRoles(String profileTarget, Map<String, JobAnalysisResponse> analyses) {
        Map<String, List<BigDecimal>> scoresByRole = new LinkedHashMap<>();
        Map<String, String> label = new LinkedHashMap<>();
        Map<String, List<ExampleJob>> examples = new LinkedHashMap<>();
        for (Map.Entry<String, JobAnalysisResponse> e : analyses.entrySet()) {
            JobPosting posting = jobPostingRepository.findById(e.getValue().jobPostingId()).orElse(null);
            if (posting == null) {
                continue;
            }
            String role = posting.getPosition().trim().toLowerCase(Locale.ROOT);
            label.putIfAbsent(role, posting.getPosition().trim());
            scoresByRole.computeIfAbsent(role, k -> new ArrayList<>());
            if (e.getValue().technicalScore() != null) {
                scoresByRole.get(role).add(e.getValue().technicalScore());
            }
            examples.computeIfAbsent(role, k -> new ArrayList<>()).add(new ExampleJob(posting.getId(), posting.getCompany()));
        }
        return examples.entrySet().stream()
                .sorted(Comparator.comparingInt((Map.Entry<String, List<ExampleJob>> en) -> en.getValue().size()).reversed()
                        .thenComparing(Map.Entry::getKey))
                .limit(4)
                .map(en -> {
                    List<BigDecimal> scores = scoresByRole.get(en.getKey());
                    BigDecimal avg = scores.isEmpty() ? null : scores.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                            .divide(BigDecimal.valueOf(scores.size()), 1, RoundingMode.HALF_UP);
                    boolean isTarget = profileTarget != null && !profileTarget.isBlank()
                            && (en.getKey().contains(profileTarget.trim().toLowerCase(Locale.ROOT))
                                    || profileTarget.trim().toLowerCase(Locale.ROOT).contains(en.getKey()));
                    return new TargetRole(label.get(en.getKey()), en.getValue().size(), avg, isTarget,
                            en.getValue().stream().limit(3).toList());
                })
                .toList();
    }
}
