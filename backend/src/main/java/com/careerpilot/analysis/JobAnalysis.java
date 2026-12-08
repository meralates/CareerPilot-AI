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
import java.math.BigDecimal;

/**
 * Bir ilan + CV sürümü için AI uyumluluk analizi sonucu. {@code cacheKey}, aynı ilan/CV/profil
 * sürümü ve prompt şablonu değişmedikçe analizin yeniden kullanılmasını sağlar (NFR-02/03).
 * Yalnızca {@code status=SUCCESS} satırlar {@code cacheKey} üzerinde eşsizdir (bkz. V4
 * migration'daki kısmi unique index — V3'teki {@code resume_parse_result} ile aynı desen).
 */
@Entity
@Table(name = "job_analysis")
public class JobAnalysis extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_posting_id", nullable = false)
    private JobPosting jobPosting;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resume_id", nullable = false)
    private Resume resume;

    @Column(name = "profile_version_hash", nullable = false, length = 64)
    private String profileVersionHash;

    @Column(name = "model_used", nullable = false, length = 100)
    private String modelUsed;

    @Column(name = "prompt_version", nullable = false, length = 20)
    private String promptVersion;

    @Column(name = "technical_score", precision = 5, scale = 2)
    private BigDecimal technicalScore;

    @Column(name = "coverage_ratio", precision = 5, scale = 2)
    private BigDecimal coverageRatio;

    @Column(name = "cache_key", nullable = false, length = 128)
    private String cacheKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private AnalysisStatus status;

    /** İlgili ilan metni veya profil/CV verisi bu analizden sonra değiştiğinde true olur. */
    @Column(name = "outdated", nullable = false)
    private boolean outdated;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "input_tokens")
    private Integer inputTokens;

    @Column(name = "output_tokens")
    private Integer outputTokens;

    /** Zorunlu deneyim koşulu karşılanıyor mu — teknik puandan ayrı tutulur (FR-04). Bu
     * kategoride hiç zorunlu gereksinim yoksa null (uygulanamaz). */
    @Enumerated(EnumType.STRING)
    @Column(name = "experience_eligibility", length = 20)
    private RequirementMatchStatus experienceEligibility;

    @Enumerated(EnumType.STRING)
    @Column(name = "education_eligibility", length = 20)
    private RequirementMatchStatus educationEligibility;

    @Enumerated(EnumType.STRING)
    @Column(name = "language_eligibility", length = 20)
    private RequirementMatchStatus languageEligibility;

    public JobPosting getJobPosting() {
        return jobPosting;
    }

    public void setJobPosting(JobPosting jobPosting) {
        this.jobPosting = jobPosting;
    }

    public Resume getResume() {
        return resume;
    }

    public void setResume(Resume resume) {
        this.resume = resume;
    }

    public String getProfileVersionHash() {
        return profileVersionHash;
    }

    public void setProfileVersionHash(String profileVersionHash) {
        this.profileVersionHash = profileVersionHash;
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

    public BigDecimal getTechnicalScore() {
        return technicalScore;
    }

    public void setTechnicalScore(BigDecimal technicalScore) {
        this.technicalScore = technicalScore;
    }

    public BigDecimal getCoverageRatio() {
        return coverageRatio;
    }

    public void setCoverageRatio(BigDecimal coverageRatio) {
        this.coverageRatio = coverageRatio;
    }

    public String getCacheKey() {
        return cacheKey;
    }

    public void setCacheKey(String cacheKey) {
        this.cacheKey = cacheKey;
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

    public RequirementMatchStatus getExperienceEligibility() {
        return experienceEligibility;
    }

    public void setExperienceEligibility(RequirementMatchStatus experienceEligibility) {
        this.experienceEligibility = experienceEligibility;
    }

    public RequirementMatchStatus getEducationEligibility() {
        return educationEligibility;
    }

    public void setEducationEligibility(RequirementMatchStatus educationEligibility) {
        this.educationEligibility = educationEligibility;
    }

    public RequirementMatchStatus getLanguageEligibility() {
        return languageEligibility;
    }

    public void setLanguageEligibility(RequirementMatchStatus languageEligibility) {
        this.languageEligibility = languageEligibility;
    }
}
