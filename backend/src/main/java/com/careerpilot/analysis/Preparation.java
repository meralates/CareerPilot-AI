package com.careerpilot.analysis;

import com.careerpilot.common.BaseEntity;
import com.careerpilot.job.JobPosting;
import com.careerpilot.profile.Resume;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * CV Optimizer önerisi (FR-09) veya Interview Preparation rehberi (FR-10) çıktısı. İlgili ilana
 * zorunlu olarak, kullanılan analiz ve CV/profil sürümüne ise opsiyonel olarak bağlanır (ikisi
 * olmadan da ilan+profil bağlamından mülakat rehberi üretilebilir — FR-10). {@code content},
 * türe göre doğrulanmış bir öneri/konu listesinin JSON serisidir (bkz. {@code CvOptimizationService}/
 * {@code InterviewPreparationService}) — {@code ResumeParseResult.extractedData} ile aynı desen.
 * Önbellek/outdated/force-reanalysis alanları {@code JobAnalysis} ile birebir aynı mantığı izler.
 */
@Entity
@Table(name = "preparation")
public class Preparation extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_posting_id", nullable = false)
    private JobPosting jobPosting;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_analysis_id")
    private JobAnalysis jobAnalysis;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resume_id")
    private Resume resume;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private PreparationType type;

    /** SUCCESS iken doğrulanmış öneri/konu listesinin JSON serisi; FAILED iken null. */
    @Column(name = "content", columnDefinition = "TEXT")
    private String content;

    @Column(name = "model_used", nullable = false, length = 100)
    private String modelUsed;

    @Column(name = "prompt_version", nullable = false, length = 20)
    private String promptVersion;

    @Column(name = "cache_key", nullable = false, length = 128)
    private String cacheKey;

    /** Üretildiği andaki doğrulanmış profil/portföy verisinin hash'i (bkz. {@code JobAnalysis.profileVersionHash}). */
    @Column(name = "profile_version_hash", length = 64)
    private String profileVersionHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private AnalysisStatus status;

    /** İlgili ilan metni, CV veya profil bu kayıttan sonra değiştiğinde true olur. */
    @Column(name = "outdated", nullable = false)
    private boolean outdated;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "input_tokens")
    private Integer inputTokens;

    @Column(name = "output_tokens")
    private Integer outputTokens;

    public JobPosting getJobPosting() {
        return jobPosting;
    }

    public void setJobPosting(JobPosting jobPosting) {
        this.jobPosting = jobPosting;
    }

    public JobAnalysis getJobAnalysis() {
        return jobAnalysis;
    }

    public void setJobAnalysis(JobAnalysis jobAnalysis) {
        this.jobAnalysis = jobAnalysis;
    }

    public Resume getResume() {
        return resume;
    }

    public void setResume(Resume resume) {
        this.resume = resume;
    }

    public PreparationType getType() {
        return type;
    }

    public void setType(PreparationType type) {
        this.type = type;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getModelUsed() {
        return modelUsed;
    }

    public void setModelUsed(String modelUsed) {
        this.modelUsed = modelUsed;
    }

    public String getPromptVersion() {
        return promptVersion;
    }

    public void setPromptVersion(String promptVersion) {
        this.promptVersion = promptVersion;
    }

    public String getCacheKey() {
        return cacheKey;
    }

    public void setCacheKey(String cacheKey) {
        this.cacheKey = cacheKey;
    }

    public String getProfileVersionHash() {
        return profileVersionHash;
    }

    public void setProfileVersionHash(String profileVersionHash) {
        this.profileVersionHash = profileVersionHash;
    }

    public AnalysisStatus getStatus() {
        return status;
    }

    public void setStatus(AnalysisStatus status) {
        this.status = status;
    }

    public boolean isOutdated() {
        return outdated;
    }

    public void setOutdated(boolean outdated) {
        this.outdated = outdated;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public Integer getInputTokens() {
        return inputTokens;
    }

    public void setInputTokens(Integer inputTokens) {
        this.inputTokens = inputTokens;
    }

    public Integer getOutputTokens() {
        return outputTokens;
    }

    public void setOutputTokens(Integer outputTokens) {
        this.outputTokens = outputTokens;
    }
}
