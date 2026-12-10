package com.careerpilot.analysis;

import com.careerpilot.ai.AiException;
import com.careerpilot.analysis.dto.AnalysisHistoryEntry;
import com.careerpilot.analysis.dto.AnalyzeSelectedDtos.ItemResult;
import com.careerpilot.analysis.dto.AnalyzeSelectedDtos.Response;
import com.careerpilot.common.BadRequestException;
import com.careerpilot.common.CurrentUser;
import com.careerpilot.common.ResourceNotFoundException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Job Analysis geçmişi + kullanıcının seçtiği ilanları analiz etme (toplu içe aktarma otomatik analiz başlatmaz). */
@Service
public class AnalysisHistoryService {

    private static final int HISTORY_LIMIT = 500;

    private final JobAnalysisRepository jobAnalysisRepository;
    private final JobAnalysisService jobAnalysisService;
    private final CurrentUser currentUser;

    public AnalysisHistoryService(JobAnalysisRepository jobAnalysisRepository, JobAnalysisService jobAnalysisService,
            CurrentUser currentUser) {
        this.jobAnalysisRepository = jobAnalysisRepository;
        this.jobAnalysisService = jobAnalysisService;
        this.currentUser = currentUser;
    }

    // readOnly=true YAPILAMAZ: outdated ("Needs re-analysis") bayrağı burada tazelenir.
    @Transactional
    public List<AnalysisHistoryEntry> history() {
        List<JobAnalysis> analyses = jobAnalysisRepository.findRecentWithJob(
                currentUser.id(), AnalysisStatus.SUCCESS, PageRequest.of(0, HISTORY_LIMIT));
        analyses.stream().map(a -> a.getJobPosting().getId()).distinct().forEach(jobAnalysisService::findLatestIfExists);
        return analyses.stream()
                .map(a -> new AnalysisHistoryEntry(a.getId(), a.getJobPosting().getId(), a.getJobPosting().getCompany(),
                        a.getJobPosting().getPosition(), a.getTechnicalScore(), a.getCoverageRatio(), a.isOutdated(),
                        a.getModelUsed(), a.getCreatedAt(),
                        !a.getJobPosting().isDraft(), OpportunityIdentity.key(a.getJobPosting())))
                .toList();
    }

    /**
     * BİLEREK @Transactional DEĞİL: her {@code analyze} çağrısı kendi transaction'ında çalışır; bir ilanın AI hatası
     * diğerlerini veya sonuç raporunu bozmaz (ortak transaction rollback-only olurdu, bkz. CHALLENGES #13).
     */
    public Response analyzeSelected(List<Long> jobPostingIds) {
        List<Long> ids = jobPostingIds.stream().distinct().toList();
        List<ItemResult> results = new ArrayList<>();
        for (Long id : ids) {
            try {
                jobAnalysisService.analyze(id, false);
                results.add(new ItemResult(id, true, null));
            } catch (AiException | BadRequestException | ResourceNotFoundException ex) {
                results.add(new ItemResult(id, false, ex.getMessage()));
            }
        }
        int ok = (int) results.stream().filter(ItemResult::success).count();
        return new Response(ids.size(), ok, ids.size() - ok, results);
    }
}
