package com.careerpilot.analysis.opportunity;

import com.careerpilot.analysis.dto.JobAnalysisResponse;
import com.careerpilot.network.CompanyNameMatcher.Confidence;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Dashboard AI Job Analyzer istek/yanıt tipleri (Sprint 7). */
public final class OpportunityDtos {

    private OpportunityDtos() {
    }

    /**
     * {@code input}: Dashboard'daki TEK alan (bağlantı veya ilan metni — otomatik ayrılır). {@code url}/{@code text}
     * eski ayrı-alan biçimidir: metin verilirse URL yalnızca üstveridir (çekilmez). Uzun (ör. LinkedIn) bağlantılar
     * doğrulamada takılmasın diye sınır geniştir; takip parametreleri temizlendikten sonra saklanan URL ≤ 500 olmalıdır.
     */
    public record AnalyzeRequest(@Size(max = 4000, message = "The link is too long (maximum 4000 characters).") String url,
            @Size(max = 30000, message = "The job description is too long (maximum 30000 characters).") String text,
            @Size(max = 30000, message = "The input is too long (maximum 30000 characters).") String input, Boolean force) {

        public boolean forced() {
            return Boolean.TRUE.equals(force);
        }
    }

    public record JobSummary(Long id, String company, String position, String seniority, String location,
            String workMode, String url, LocalDate deadline) {
    }

    public record ExperienceHighlight(String title, String reason, String evidence) {
    }

    public record SummaryChange(String current, String suggested, String rationale, String evidence) {
    }

    public record SkillChange(String action, String skill, String rationale) {
    }

    public record WordingExample(String current, String suggested, String rationale) {
    }

    public record CvStrategy(String currentCvFocus, String targetFocus, boolean needsTailoredCv, String recommendation,
            List<ExperienceHighlight> experiencesToHighlight, SummaryChange professionalSummary,
            List<SkillChange> technicalSkillsChanges, List<WordingExample> wordingExamples) {
    }

    public record ProjectRecommendation(Long projectId, String name, String relevance, List<String> technologies,
            List<String> contributionsToEmphasize) {
    }

    public record NetworkMatch(Long contactId, String fullName, String position, String company, List<String> categories,
            Confidence confidence) {
    }

    public record NetworkIntelligence(List<NetworkMatch> matches, String reminder, String note) {
    }

    public record NextAction(String priority, String type, String text, String skill, Long contactId,
            boolean alreadyLearningGoal) {
    }

    /** {@code rulesOutdated}: analiz, geçerli analiz kurallarından/prompt sürümünden önce üretildi (silinmez, "Re-analyze" önerilir). */
    public record Meta(boolean cached, String modelUsed, String promptVersion, Integer inputTokens, Integer outputTokens,
            Long latencyMs, Instant analyzedAt, boolean outdated, boolean rulesOutdated) {
    }

    /** Zorunlu gereksinim durumu (alternatif gruplar tek birim sayılır). */
    public record MandatoryStatus(int total, int met, int partial, int missing, int unverified) {
    }

    /**
     * Kompakt karar özeti — tamamen deterministik. {@code recommendation}: STRONG_MATCH | CONSIDER_APPLYING |
     * REVIEW_REQUIREMENTS | LOW_PRIORITY. Bu bir BAŞVURU ÖNCELİĞİDİR (profil ve ilan gereksinimlerine dayalı), işe alınma
     * olasılığı değildir.
     */
    public record Decision(String recommendation, String label, String reason, MandatoryStatus mandatory,
            List<String> strengths, List<String> concerns) {
    }

    /** Birleşik sonuç. {@code compatibility} mevcut deterministik puanlama sonucudur (işe alım olasılığı DEĞİLDİR). */
    public record OpportunityResponse(JobSummary job, boolean saved, boolean tracked, Decision decision,
            JobAnalysisResponse compatibility, String assessment, CvStrategy cvStrategy, List<ProjectRecommendation> projects, NetworkIntelligence network,
            List<NextAction> nextActions, List<String> warnings, Meta meta, String disclaimer) {
    }

    /** Aksiyon sonucu: kayıt/başvuru takibi. */
    public record SaveResult(Long jobPostingId, boolean saved, Long applicationId) {
    }

    /** Stored (DB'de JSON) kısım: doğrulanmış AI çıktısı. */
    public record StoredStrategy(String assessment, CvStrategy cvStrategy, List<ProjectRecommendation> projects,
            List<NextAction> nextActions, List<String> warnings) {
    }
}
