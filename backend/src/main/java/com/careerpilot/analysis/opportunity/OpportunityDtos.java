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

    /** {@code url} ve/veya {@code text}: metin verilirse URL yalnızca üstveridir (çekilmez). */
    public record AnalyzeRequest(@Size(max = 500) String url, @Size(max = 30000) String text, Boolean force) {

        public boolean forced() {
            return Boolean.TRUE.equals(force);
        }
    }

    public record JobSummary(Long id, String company, String position, String seniority, String location,
            String workMode, String url, LocalDate deadline) {
    }

    public record ExperienceHighlight(String title, String reason, String evidence) {
    }

    public record SummaryChange(String current, String suggested, String rationale) {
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

    public record Meta(boolean cached, String modelUsed, String promptVersion, Integer inputTokens, Integer outputTokens,
            Long latencyMs, Instant analyzedAt, boolean outdated) {
    }

    /** Birleşik sonuç. {@code compatibility} mevcut deterministik puanlama sonucudur (işe alım olasılığı DEĞİLDİR). */
    public record OpportunityResponse(JobSummary job, boolean saved, boolean tracked, JobAnalysisResponse compatibility,
            String assessment, CvStrategy cvStrategy, List<ProjectRecommendation> projects, NetworkIntelligence network,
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
