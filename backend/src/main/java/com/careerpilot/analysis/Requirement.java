package com.careerpilot.analysis;

import com.careerpilot.common.BaseEntity;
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
 * İlan metninden çıkarılan tek bir gereksinim maddesi. {@code sourceEvidence} ilan metnindeki
 * kaynak kanıtı, {@code userEvidence} ise kullanıcının CV/portföy/yetkinlik kanıtıdır — bu ikisi
 * kasıtlı olarak ayrı sütunlarda tutulur, birbirine karıştırılmaz.
 */
@Entity
@Table(name = "requirement")
public class Requirement extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_analysis_id", nullable = false)
    private JobAnalysis jobAnalysis;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 20)
    private RequirementCategory category;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "requirement_text", nullable = false, columnDefinition = "TEXT")
    private String requirementText;

    /** İlanda açıkça belirtilmişse minimum deneyim/seviye (serbest metin) — belirtilmemişse null,
     * AI veya backend tarafından asla uydurulmaz. */
    @Column(name = "minimum_level", length = 200)
    private String minimumLevel;

    @Enumerated(EnumType.STRING)
    @Column(name = "importance", nullable = false, length = 20)
    private RequirementImportance importance;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_status", nullable = false, length = 20)
    private RequirementMatchStatus matchStatus;

    /** İlan metninden alınan kaynak kanıt. */
    @Column(name = "source_evidence", columnDefinition = "TEXT")
    private String sourceEvidence;

    /** Kullanıcının CV/portföy/yetkinlik kanıtı (doğrulanamadıysa null). */
    @Column(name = "user_evidence", columnDefinition = "TEXT")
    private String userEvidence;

    @Column(name = "weight", nullable = false, precision = 4, scale = 2)
    private BigDecimal weight;

    /** "A OR B" gereksinimlerinin ortak etiketi (aynı etiket = tek birim); null = bağımsız gereksinim. */
    @Column(name = "alternative_group", length = 40)
    private String alternativeGroup;

    /** Eşleşme kanıtının türü (bkz. {@link EvidenceBasis}); null = kanıt türü kaydedilmemiş eski analiz. */
    @Enumerated(EnumType.STRING)
    @Column(name = "evidence_basis", length = 20)
    private EvidenceBasis evidenceBasis;

    public String getAlternativeGroup() {
        return alternativeGroup;
    }

    public void setAlternativeGroup(String alternativeGroup) {
        this.alternativeGroup = alternativeGroup;
    }

    public EvidenceBasis getEvidenceBasis() {
        return evidenceBasis;
    }

    public void setEvidenceBasis(EvidenceBasis evidenceBasis) {
        this.evidenceBasis = evidenceBasis;
    }

    public JobAnalysis getJobAnalysis() {
        return jobAnalysis;
    }

    public void setJobAnalysis(JobAnalysis jobAnalysis) {
        this.jobAnalysis = jobAnalysis;
    }

    public RequirementCategory getCategory() {
        return category;
    }

    public void setCategory(RequirementCategory category) {
        this.category = category;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getRequirementText() {
        return requirementText;
    }

    public void setRequirementText(String requirementText) {
        this.requirementText = requirementText;
    }

    public String getMinimumLevel() {
        return minimumLevel;
    }

    public void setMinimumLevel(String minimumLevel) {
        this.minimumLevel = minimumLevel;
    }

    public RequirementImportance getImportance() {
        return importance;
    }

    public void setImportance(RequirementImportance importance) {
        this.importance = importance;
    }

    public RequirementMatchStatus getMatchStatus() {
        return matchStatus;
    }

    public void setMatchStatus(RequirementMatchStatus matchStatus) {
        this.matchStatus = matchStatus;
    }

    public String getSourceEvidence() {
        return sourceEvidence;
    }

    public void setSourceEvidence(String sourceEvidence) {
        this.sourceEvidence = sourceEvidence;
    }

    public String getUserEvidence() {
        return userEvidence;
    }

    public void setUserEvidence(String userEvidence) {
        this.userEvidence = userEvidence;
    }

    public BigDecimal getWeight() {
        return weight;
    }

    public void setWeight(BigDecimal weight) {
        this.weight = weight;
    }
}
