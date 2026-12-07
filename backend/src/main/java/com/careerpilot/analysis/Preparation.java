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
 * CV önerisi, mülakat rehberi veya ön yazı çıktısı. İlgili ilana zorunlu olarak,
 * kullanılan analiz ve CV/profil sürümüne ise opsiyonel olarak bağlanır (ikisi olmadan da
 * ilan+profil bağlamından mülakat rehberi üretilebilir — FR-10).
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

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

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
}
