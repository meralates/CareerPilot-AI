package com.careerpilot.analysis;

import com.careerpilot.analysis.dto.BulkJobAnalysisResponse;
import com.careerpilot.analysis.dto.JobAnalysisResponse;
import com.careerpilot.analysis.dto.RejectionAnalysisResponse;
import com.careerpilot.analysis.dto.RejectionAnalysisResponse.FeedbackEntry;
import com.careerpilot.analysis.dto.RejectionAnalysisResponse.PossibleMismatch;
import com.careerpilot.analysis.dto.RejectionAnalysisResponse.ReasonCount;
import com.careerpilot.analysis.dto.RequirementResponse;
import com.careerpilot.job.ApplicationService;
import com.careerpilot.job.ApplicationStatus;
import com.careerpilot.job.JobPostingService;
import com.careerpilot.job.RejectionReason;
import com.careerpilot.job.dto.ApplicationResponse;
import com.careerpilot.job.dto.JobPostingResponse;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Şirketin belirttiği ret gerekçeleri ile analizden türetilen olası uyumsuzlukları AYRI tutar. AI çağrısı yoktur:
 * "olası uyumsuzluk" = reddedilen bir başvurunun ilanında, analiz anında zorunlu olup eksik/kısmi görünen
 * gereksinimlerdir — bu, şirketin söylediği bir gerekçe değildir. Yanıt alınmaması (APPLIED + şirket yanıtı yok) ret sayılmaz.
 */
@Service
public class RejectionAnalysisService {

    private static final int MAX_ITEMS = 10;

    private final ApplicationService applicationService;
    private final JobPostingService jobPostingService;
    private final JobAnalysisService jobAnalysisService;
    private final BulkJobAnalysisService bulkJobAnalysisService;
    private final com.careerpilot.common.CurrentUser currentUser;
    private final com.careerpilot.job.JobPostingRepository jobPostingRepository;

    public RejectionAnalysisService(ApplicationService applicationService, JobPostingService jobPostingService,
            JobAnalysisService jobAnalysisService, BulkJobAnalysisService bulkJobAnalysisService,
            com.careerpilot.common.CurrentUser currentUser, com.careerpilot.job.JobPostingRepository jobPostingRepository) {
        this.applicationService = applicationService;
        this.jobPostingService = jobPostingService;
        this.jobAnalysisService = jobAnalysisService;
        this.bulkJobAnalysisService = bulkJobAnalysisService;
        this.currentUser = currentUser;
        this.jobPostingRepository = jobPostingRepository;
    }

    @Transactional
    public RejectionAnalysisResponse analyze() {
        List<ApplicationResponse> submitted = applicationService.list(null).stream()
                .filter(a -> a.status() != ApplicationStatus.SAVED).toList();
        List<ApplicationResponse> rejected = submitted.stream().filter(a -> a.status() == ApplicationStatus.REJECTED).toList();
        int noResponse = (int) submitted.stream()
                .filter(a -> a.status() == ApplicationStatus.APPLIED && a.firstResponseAt() == null).count();

        Map<RejectionReason, Integer> byReason = new EnumMap<>(RejectionReason.class);
        int notRecorded = 0;
        List<FeedbackEntry> feedback = new ArrayList<>();
        Map<Long, JobPostingResponse> jobs = new LinkedHashMap<>();
        for (ApplicationResponse app : rejected) {
            if (app.rejectionReason() == null) {
                notRecorded++;
            } else {
                byReason.merge(app.rejectionReason(), 1, Integer::sum);
            }
            if (app.companyFeedback() != null) {
                JobPostingResponse job = jobs.computeIfAbsent(app.jobPostingId(), jobPostingService::get);
                feedback.add(new FeedbackEntry(app.id(), job.id(), job.company(), job.position(),
                        app.rejectionReason(), app.companyFeedback()));
            }
        }
        List<ReasonCount> stated = byReason.entrySet().stream().map(e -> new ReasonCount(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingInt(ReasonCount::count).reversed()).toList();

        // Olası uyumsuzluklar: reddedilen başvuruların ilan analizinden (şirket gerekçesi DEĞİL)
        Map<String, int[]> mismatchCounts = new LinkedHashMap<>(); // key -> {count, mandatory}
        Map<String, String[]> mismatchLabels = new LinkedHashMap<>();
        int withAnalysis = 0;
        for (ApplicationResponse app : rejected) {
            Optional<JobAnalysisResponse> analysis = jobAnalysisService.findLatestIfExists(app.jobPostingId());
            if (analysis.isEmpty()) {
                continue;
            }
            withAnalysis++;
            for (RequirementResponse r : analysis.get().requirements()) {
                boolean gap = r.matchStatus() == RequirementMatchStatus.MISSING || r.matchStatus() == RequirementMatchStatus.PARTIAL;
                if (!gap || r.importance() != RequirementImportance.MANDATORY) {
                    continue;
                }
                String key = r.category() + "|" + TechnologyNormalizer.normalize(r.name());
                mismatchCounts.computeIfAbsent(key, k -> new int[2])[0]++;
                mismatchCounts.get(key)[1]++;
                mismatchLabels.putIfAbsent(key, new String[] {r.name(), r.category().name()});
            }
        }
        List<PossibleMismatch> possible = mismatchCounts.entrySet().stream()
                .map(e -> new PossibleMismatch(mismatchLabels.get(e.getKey())[0], mismatchLabels.get(e.getKey())[1],
                        e.getValue()[0], e.getValue()[1]))
                .sorted(Comparator.comparingInt(PossibleMismatch::count).reversed().thenComparing(PossibleMismatch::name))
                .limit(MAX_ITEMS).toList();

        // Tekrarlayan skill gap: tüm analiz edilmiş ilanlardan (başvuru sonucundan bağımsız)
        List<Long> allJobIds = jobPostingRepository
                .search(currentUser.id(), null, null, null, org.springframework.data.domain.Pageable.unpaged())
                .getContent().stream().map(com.careerpilot.job.JobPosting::getId).toList();
        List<PossibleMismatch> recurring = List.of();
        if (!allJobIds.isEmpty()) {
            BulkJobAnalysisResponse bulk = bulkJobAnalysisService.analyze(allJobIds);
            recurring = bulk.topSkillGaps().stream().limit(MAX_ITEMS)
                    .map(t -> new PossibleMismatch(t.name(), "SKILL", t.gapCount(), t.mandatoryCount())).toList();
        }

        return new RejectionAnalysisResponse(submitted.size(), rejected.size(), noResponse, notRecorded, stated, feedback,
                possible, withAnalysis, recurring,
                "These are reasons YOU recorded as stated by the company. \"Unknown\" means the company gave no reason. "
                        + "Applications without a reply are not counted as rejections.",
                "Possible mismatches are inferred from your job analyses (mandatory requirements that looked missing or "
                        + "partial when analyzed). They are NOT reasons given by any company and may have had no influence on the decision.");
    }
}
