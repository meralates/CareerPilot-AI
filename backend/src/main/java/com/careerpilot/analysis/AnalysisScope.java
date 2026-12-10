package com.careerpilot.analysis;

import com.careerpilot.analysis.dto.JobAnalysisResponse;
import com.careerpilot.common.CurrentUser;
import com.careerpilot.job.JobPosting;
import com.careerpilot.job.JobPostingRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dashboard önerileri, Market &amp; Skill Gap ve Career Reports'un ORTAK analiz kapsamı: kullanıcının başarılı ilan
 * analizleri (ilan kaydedilmiş olsun olmasın). Aynı fırsat bir kez sayılır (güncel olan, sonra en yeni analiz);
 * güncelliğini kaybeden analizler ayrı listelenir. Hiçbir kayıt silinmez, AI çağrısı yoktur.
 */
@Service
public class AnalysisScope {

    /** {@code saved}: bu fırsatın kayıtlarından en az biri kullanıcı tarafından kaydedilmiş. */
    public record Entry(JobPosting posting, JobAnalysisResponse analysis, boolean saved) {
    }

    /** {@code postings}: kullanıcının tüm ilan kayıtları (analiz edilen taslaklar dahil). */
    public record Result(List<JobPosting> postings, List<Entry> current, List<Entry> outdated, Set<Long> analyzedPostingIds,
            int duplicatesIgnored) {
    }

    private final JobPostingRepository jobPostingRepository;
    private final JobAnalysisService jobAnalysisService;
    private final CurrentUser currentUser;

    public AnalysisScope(JobPostingRepository jobPostingRepository, JobAnalysisService jobAnalysisService,
            CurrentUser currentUser) {
        this.jobPostingRepository = jobPostingRepository;
        this.jobAnalysisService = jobAnalysisService;
        this.currentUser = currentUser;
    }

    // readOnly=true YAPILAMAZ: findLatestIfExists outdated bayrağını tazelerken yazabilir (bkz. CHALLENGES #13).
    @Transactional
    public Result load() {
        List<JobPosting> postings = jobPostingRepository.findByOwnerIdOrderByCreatedAtDesc(currentUser.id());
        Map<String, Entry> best = new LinkedHashMap<>();
        Set<String> savedKeys = new HashSet<>();
        Set<Long> analyzedIds = new HashSet<>();
        int duplicates = 0;
        for (JobPosting posting : postings) {
            String key = OpportunityIdentity.key(posting);
            if (!posting.isDraft()) {
                savedKeys.add(key);
            }
            Optional<JobAnalysisResponse> latest = jobAnalysisService.findLatestIfExists(posting.getId());
            if (latest.isEmpty()) {
                continue;
            }
            analyzedIds.add(posting.getId());
            Entry chosen = best.get(key);
            if (chosen != null) {
                duplicates++;
                if (!prefer(latest.get(), chosen.analysis())) {
                    continue;
                }
            }
            best.put(key, new Entry(posting, latest.get(), false));
        }
        List<Entry> current = new ArrayList<>();
        List<Entry> outdated = new ArrayList<>();
        best.forEach((key, e) -> (e.analysis().outdated() ? outdated : current)
                .add(new Entry(e.posting(), e.analysis(), savedKeys.contains(key))));
        return new Result(postings, current, outdated, analyzedIds, duplicates);
    }

    private static boolean prefer(JobAnalysisResponse candidate, JobAnalysisResponse chosen) {
        if (candidate.outdated() != chosen.outdated()) {
            return !candidate.outdated();
        }
        return candidate.createdAt().isAfter(chosen.createdAt());
    }
}
