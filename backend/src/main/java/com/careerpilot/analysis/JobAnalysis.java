package com.careerpilot.analysis;

import com.careerpilot.common.BaseEntity;
import com.careerpilot.job.JobPosting;
import com.careerpilot.profile.Resume;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/**
 * Bir ilan + CV sürümü için AI uyumluluk analizi sonucu. {@code cacheKey}, aynı ilan/CV/profil
 * sürümü ve prompt şablonu değişmedikçe analizin yeniden kullanılmasını sağlar (NFR-02/03).
 */
@Entity
@Table(name = "job_analysis", uniqueConstraints = {
        @jakarta.persistence.UniqueConstraint(name = "uq_job_analysis_cache_key", columnNames = "cache_key")
})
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
}
