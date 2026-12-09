package com.careerpilot.analysis;

import com.careerpilot.analysis.dto.BulkJobAnalysisResponse;
import com.careerpilot.analysis.dto.JobAnalysisResponse;
import com.careerpilot.analysis.dto.SkillGapResponse;
import com.careerpilot.analysis.dto.SkillGapResponse.Coverage;
import com.careerpilot.analysis.dto.SkillGapResponse.GroupComparison;
import com.careerpilot.analysis.dto.SkillGapResponse.SkillDemand;
import com.careerpilot.analysis.dto.SkillGapResponse.TargetRoleCompatibility;
import com.careerpilot.analysis.dto.TechnologyFrequency;
import com.careerpilot.common.CurrentUser;
import com.careerpilot.job.JobPosting;
import com.careerpilot.job.JobPostingRepository;
import com.careerpilot.job.WorkMode;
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
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mevcut Bulk Job Analysis altyapısını ({@link BulkJobAnalysisService}) yeniden kullanarak kişisel yetkinlik açığı
 * analizi üretir. AI çağrısı YAPMAZ; tüm frekanslar kaydedilmiş analizlerden deterministik hesaplanır.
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

    private final JobPostingRepository jobPostingRepository;
    private final BulkJobAnalysisService bulkJobAnalysisService;
    private final JobAnalysisService jobAnalysisService;
    private final SkillRepository skillRepository;
    private final ProfileService profileService;
    private final CurrentUser currentUser;

    public MarketSkillGapService(JobPostingRepository jobPostingRepository, BulkJobAnalysisService bulkJobAnalysisService,
            JobAnalysisService jobAnalysisService, SkillRepository skillRepository, ProfileService profileService,
            CurrentUser currentUser) {
        this.jobPostingRepository = jobPostingRepository;
        this.bulkJobAnalysisService = bulkJobAnalysisService;
        this.jobAnalysisService = jobAnalysisService;
        this.skillRepository = skillRepository;
        this.profileService = profileService;
        this.currentUser = currentUser;
    }

    // readOnly=true YAPILAMAZ: findLatestIfExists outdated bayrağını tazelerken yazabilir (bkz. CHALLENGES #13).
    @Transactional
    public SkillGapResponse analyze(String role, String seniority) {
        List<JobPosting> jobs = jobPostingRepository
                .search(currentUser.id(), null, blankToNull(seniority), (WorkMode) null, Pageable.unpaged()).getContent().stream()
                .filter(j -> role == null || role.isBlank() || j.getPosition().toLowerCase(Locale.ROOT).contains(role.trim().toLowerCase(Locale.ROOT)))
                .toList();
        List<Long> ids = jobs.stream().map(JobPosting::getId).toList();

        BulkJobAnalysisResponse bulk = ids.isEmpty() ? null : bulkJobAnalysisService.analyze(ids);
        Map<Long, BigDecimal> scoreByJob = new LinkedHashMap<>();
        for (JobPosting job : jobs) {
            Optional<JobAnalysisResponse> latest = jobAnalysisService.findLatestIfExists(job.getId());
            latest.ifPresent(a -> scoreByJob.put(job.getId(), a.technicalScore()));
        }

        int analyzed = bulk == null ? 0 : bulk.analyzedCount();
        Coverage coverage = new Coverage(jobs.size(), analyzed, bulk == null ? 0 : bulk.notAnalyzedCount(),
                bulk == null ? 0 : bulk.outdatedCount(), bulk == null ? null : bulk.coverageRate(),
                "Job postings you saved in CareerPilot that have an AI analysis (not a market-wide survey)");

        List<Skill> inventory = skillRepository.findByUserProfileIdOrderByNameAsc(profileService.getOrCreateProfile().getId());
        Map<String, Skill> inventoryByName = new LinkedHashMap<>();
        for (Skill s : inventory) {
            inventoryByName.putIfAbsent(TechnologyNormalizer.normalize(s.getName()), s);
        }

        List<SkillDemand> skills = new ArrayList<>();
        if (bulk != null) {
            for (TechnologyFrequency f : bulk.technologyFrequency().stream().limit(MAX_SKILLS).toList()) {
                Skill own = inventoryByName.get(TechnologyNormalizer.normalize(f.name()));
                skills.add(toDemand(f, analyzed, own));
            }
        }
        List<SkillDemand> priorities = skills.stream()
                .filter(s -> s.priorityScore() > 0)
                .sorted(Comparator.comparingInt(SkillDemand::priorityScore).reversed()
                        .thenComparing(Comparator.comparingInt(SkillDemand::occurrenceCount).reversed())
                        .thenComparing(SkillDemand::name))
                .limit(MAX_PRIORITIES).toList();

        String note = analyzed == 0
                ? "No analyzed job postings yet. Run an AI analysis on the jobs you saved to see skill demand."
                : analyzed < MIN_RELIABLE_JOBS
                        ? "Only " + analyzed + " analyzed job posting(s): treat these frequencies as anecdotal, not a trend."
                        : null;

        return new SkillGapResponse(coverage, skills, priorities, targetRole(jobs, scoreByJob),
                groupBy(jobs, scoreByJob, j -> j.getPosition().trim().toLowerCase(Locale.ROOT), true),
                groupBy(jobs, scoreByJob, j -> j.getSeniority() == null || j.getSeniority().isBlank() ? "Not specified" : j.getSeniority().trim(), false),
                analyzed < MIN_RELIABLE_JOBS, note,
                "Frequencies come only from the job postings you saved and analyzed. They are not a market-wide survey, "
                        + "and a missing skill here is not a verdict on your overall suitability.");
    }

    private SkillDemand toDemand(TechnologyFrequency f, int analyzed, Skill own) {
        String classification;
        if (f.missingCount() == 0 && f.partialCount() == 0 && f.metCount() > 0) {
            classification = "MATCHED";
        } else if (f.metCount() == 0 && f.partialCount() == 0 && f.missingCount() > 0) {
            classification = "MISSING";
        } else if (f.partialCount() > 0 || (f.metCount() > 0 && f.missingCount() > 0)) {
            classification = "PARTIAL";
        } else {
            classification = "UNVERIFIED";
        }
        boolean gap = classification.equals("MISSING") || classification.equals("PARTIAL");
        int score = gap ? f.mandatoryCount() * 3 + f.preferredCount() * 2 + f.unspecifiedCount() : 0;
        BigDecimal frequency = analyzed == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(f.occurrenceCount() * 100L).divide(BigDecimal.valueOf(analyzed), 1, RoundingMode.HALF_UP);
        return new SkillDemand(f.name(), f.occurrenceCount(), frequency, f.mandatoryCount(), f.preferredCount(),
                f.unspecifiedCount(), f.metCount(), f.partialCount(), f.missingCount(), f.unverifiedCount(),
                classification, own == null ? null : own.getCurrentLevel(), own == null ? null : own.getId(), own != null,
                own != null && own.isLearningGoalActive(), score);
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

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
