package com.careerpilot.analysis;

import com.careerpilot.analysis.dto.BulkJobAnalysisResponse;
import com.careerpilot.analysis.dto.ImportanceDistribution;
import com.careerpilot.analysis.dto.JobAnalysisResponse;
import com.careerpilot.analysis.dto.JobPostingAnalysisStatus;
import com.careerpilot.analysis.dto.MatchDistribution;
import com.careerpilot.analysis.dto.RequirementResponse;
import com.careerpilot.analysis.dto.TechnologyFrequency;
import com.careerpilot.job.JobPosting;
import com.careerpilot.job.JobPostingRepository;
import com.careerpilot.job.WorkMode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * FR-06 Bulk Job Analysis: kullanıcının seçtiği ilanlar üzerinden, daha önce çalıştırılmış
 * {@code JobAnalysis}/{@code Requirement} sonuçlarını yeniden kullanarak deterministik bir
 * teknoloji/yetkinlik sıklık ve dağılım özeti üretir. <b>Hiçbir AI çağrısı yapmaz</b> — yalnızca
 * zaten var olan, kaydedilmiş analiz sonuçlarını okur ve toplar; bir ilan hiç analiz edilmemişse
 * (veya analizi outdated'sa) sessizce "analiz edilmemiş"/"outdated" listelerine eklenir, asla
 * otomatik olarak yeniden analiz tetiklenmez.
 *
 * <p>Teknik kapsam {@link TechnicalScoreCalculator#TECHNICAL_CATEGORIES} ile birebir aynıdır
 * (SKILL/CERTIFICATION/SOFT_SKILL) — EXPERIENCE/EDUCATION/LANGUAGE gereksinimleri (ör. "3+ yıl
 * deneyim") karşılaştırılabilir kısa bir teknoloji adı taşımadığı ve zaten FR-04'te ilan başına
 * ayrı "eligibility" alanlarıyla raporlandığı için bu özete dahil edilmez.
 */
@Service
public class BulkJobAnalysisService {

    private final JobPostingRepository jobPostingRepository;
    private final JobAnalysisService jobAnalysisService;

    private final com.careerpilot.common.CurrentUser currentUser;

    public BulkJobAnalysisService(JobPostingRepository jobPostingRepository, JobAnalysisService jobAnalysisService,
            com.careerpilot.common.CurrentUser currentUser) {
        this.currentUser = currentUser;
        this.jobPostingRepository = jobPostingRepository;
        this.jobAnalysisService = jobAnalysisService;
    }

    // readOnly=true YAPILAMAZ: jobAnalysisService.findLatestIfExists() çağrısı, outdated
    // bayrağını tazelerken içeride bir yazma (save) yapabilir — aynı bağlantı/fiziksel
    // transaction'ı paylaşan bir salt-okunur sarmalayıcı bu yazmayı sessizce engeller (bkz.
    // CHALLENGES.md #13, aynı hata sınıfı).
    @Transactional
    public List<JobPostingAnalysisStatus> candidates(String search, String seniority) {
        List<JobPosting> saved = jobPostingRepository
                .search(currentUser.id(), blankToNull(search), blankToNull(seniority), (WorkMode) null,
                        Pageable.unpaged(Sort.by(Sort.Direction.DESC, "createdAt")))
                .getContent();
        List<JobPostingAnalysisStatus> result = new ArrayList<>(saved.stream().map(this::toStatus).toList());
        // Kaydedilmemiş ama başarıyla analiz edilmiş ilanlar da karşılaştırılabilir (fırsat başına bir kez).
        java.util.Set<String> listed = new java.util.HashSet<>(saved.stream().map(OpportunityIdentity::key).toList());
        String needle = search == null ? "" : search.trim().toLowerCase(java.util.Locale.ROOT);
        for (JobPosting posting : jobPostingRepository.findByOwnerIdOrderByCreatedAtDesc(currentUser.id())) {
            if (!posting.isDraft()
                    || !(posting.getCompany() + " " + posting.getPosition()).toLowerCase(java.util.Locale.ROOT).contains(needle)
                    || (blankToNull(seniority) != null && !seniority.equals(posting.getSeniority()))
                    || listed.contains(OpportunityIdentity.key(posting))) {
                continue;
            }
            JobPostingAnalysisStatus status = toStatus(posting);
            if (status.hasAnalysis()) {
                listed.add(OpportunityIdentity.key(posting));
                result.add(status);
            }
        }
        return result;
    }

    /** Analiz denemez; yalnızca mevcut en son analizin durumunu okur (varsa outdated bayrağını tazeler).
     * {@code findLatestIfExists} kasıtlıdır: "analiz edilmemiş ilan" burada normal bir durumdur (bkz. {@link #analyze}). */
    private JobPostingAnalysisStatus toStatus(JobPosting jobPosting) {
        Optional<JobAnalysisResponse> latest = jobAnalysisService.findLatestIfExists(jobPosting.getId());
        return status(jobPosting, latest.isPresent(), latest.map(JobAnalysisResponse::outdated).orElse(false));
    }

    private static JobPostingAnalysisStatus status(JobPosting posting, boolean hasAnalysis, boolean outdated) {
        return new JobPostingAnalysisStatus(posting.getId(), posting.getCompany(), posting.getPosition(),
                posting.getSeniority(), hasAnalysis, outdated, !posting.isDraft());
    }

    @Transactional
    public BulkJobAnalysisResponse analyze(List<Long> jobPostingIds) {
        List<Long> distinctIds = jobPostingIds.stream().distinct().toList();
        List<JobPosting> postings = jobPostingRepository.findByIdInAndOwnerId(distinctIds, currentUser.id()).stream()
                .sorted(Comparator.comparing(JobPosting::getId))
                .toList();

        List<JobPostingAnalysisStatus> notAnalyzed = new ArrayList<>();
        List<JobPostingAnalysisStatus> outdated = new ArrayList<>();
        List<JobAnalysisResponse> analyzed = new ArrayList<>();

        // findLatestIfExists() (Optional dönen) kasıtlı olarak kullanılır — getLatest()'in attığı
        // ResourceNotFoundException, kendi @Transactional sınırından geçerken (REQUIRED
        // propagation ile bu metodun paylaştığı fiziksel transaction'ı) rollback-only işaretler;
        // burada hemen yakalansa bile transaction zaten bozulur ve commit'te
        // UnexpectedRollbackException fırlatılırdı — "analiz edilmemiş ilan" ise tam olarak
        // burada normal, beklenen bir durumdur, istisnai bir durum değildir.
        for (JobPosting posting : postings) {
            Optional<JobAnalysisResponse> latest = jobAnalysisService.findLatestIfExists(posting.getId());
            if (latest.isEmpty()) {
                notAnalyzed.add(status(posting, false, false));
                continue;
            }
            analyzed.add(latest.get());
            if (latest.get().outdated()) {
                outdated.add(status(posting, true, true));
            }
        }

        // key: jobPostingId + "|" + normalizedName -> the single, most-important requirement
        // representing that technology within that one posting (dedupe rule: "aynı teknoloji bir
        // ilanda yalnızca bir kez sayılsın").
        Map<String, RequirementResponse> dedupedPerPosting = new LinkedHashMap<>();
        Map<String, String> canonicalNameByNormalized = new LinkedHashMap<>();

        for (JobAnalysisResponse analysis : analyzed) {
            for (RequirementResponse requirement : analysis.requirements()) {
                if (!TechnicalScoreCalculator.TECHNICAL_CATEGORIES.contains(requirement.category())
                        || requirement.coveredByAlternative()) { // "A OR B" ve diğer alternatif karşılıyor: boşluk değil
                    continue;
                }
                String normalized = TechnologyNormalizer.normalize(requirement.name());
                if (normalized.isEmpty()) {
                    continue;
                }
                canonicalNameByNormalized.putIfAbsent(normalized, requirement.name().trim());

                String key = analysis.jobPostingId() + "|" + normalized;
                RequirementResponse existing = dedupedPerPosting.get(key);
                if (existing == null || importanceRank(requirement.importance()) < importanceRank(existing.importance())) {
                    dedupedPerPosting.put(key, requirement);
                }
            }
        }

        Map<String, List<RequirementResponse>> byNormalizedName = new LinkedHashMap<>();
        for (Map.Entry<String, RequirementResponse> entry : dedupedPerPosting.entrySet()) {
            String normalized = entry.getKey().substring(entry.getKey().indexOf('|') + 1);
            byNormalizedName.computeIfAbsent(normalized, k -> new ArrayList<>()).add(entry.getValue());
        }

        List<TechnologyFrequency> technologyFrequency = byNormalizedName.entrySet().stream()
                .map(entry -> toFrequency(canonicalNameByNormalized.get(entry.getKey()), entry.getValue()))
                .sorted(Comparator.comparingInt(TechnologyFrequency::occurrenceCount).reversed()
                        .thenComparing(TechnologyFrequency::name))
                .toList();

        List<TechnologyFrequency> topSkillGaps = technologyFrequency.stream()
                .filter(t -> t.gapCount() > 0)
                .sorted(Comparator.comparingInt(TechnologyFrequency::gapCount).reversed()
                        .thenComparing(Comparator.comparingInt(TechnologyFrequency::occurrenceCount).reversed())
                        .thenComparing(TechnologyFrequency::name))
                .limit(15)
                .toList();

        ImportanceDistribution importanceDistribution = new ImportanceDistribution(
                technologyFrequency.stream().mapToInt(TechnologyFrequency::mandatoryCount).sum(),
                technologyFrequency.stream().mapToInt(TechnologyFrequency::preferredCount).sum(),
                technologyFrequency.stream().mapToInt(TechnologyFrequency::unspecifiedCount).sum());
        MatchDistribution matchDistribution = new MatchDistribution(
                technologyFrequency.stream().mapToInt(TechnologyFrequency::metCount).sum(),
                technologyFrequency.stream().mapToInt(TechnologyFrequency::partialCount).sum(),
                technologyFrequency.stream().mapToInt(TechnologyFrequency::missingCount).sum(),
                technologyFrequency.stream().mapToInt(TechnologyFrequency::unverifiedCount).sum());

        BigDecimal coverageRate = postings.isEmpty()
                ? null
                : BigDecimal.valueOf(analyzed.size())
                        .multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(postings.size()), 2, RoundingMode.HALF_UP);

        return BulkJobAnalysisResponse.of(
                postings.size(), analyzed.size(), notAnalyzed.size(), outdated.size(), coverageRate,
                notAnalyzed, outdated, importanceDistribution, matchDistribution, technologyFrequency, topSkillGaps);
    }

    private TechnologyFrequency toFrequency(String canonicalName, List<RequirementResponse> perPostingRequirements) {
        int mandatory = 0;
        int preferred = 0;
        int unspecified = 0;
        int met = 0;
        int partial = 0;
        int missing = 0;
        int unverified = 0;
        for (RequirementResponse requirement : perPostingRequirements) {
            switch (requirement.importance()) {
                case MANDATORY -> mandatory++;
                case PREFERRED -> preferred++;
                case UNSPECIFIED -> unspecified++;
            }
            switch (requirement.matchStatus()) {
                case MET -> met++;
                case PARTIAL -> partial++;
                case MISSING -> missing++;
                case UNVERIFIED -> unverified++;
            }
        }
        return new TechnologyFrequency(
                canonicalName, perPostingRequirements.size(), mandatory, preferred, unspecified, met, partial, missing, unverified);
    }

    private int importanceRank(RequirementImportance importance) {
        return switch (importance) {
            case MANDATORY -> 0;
            case PREFERRED -> 1;
            case UNSPECIFIED -> 2;
        };
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }
}
