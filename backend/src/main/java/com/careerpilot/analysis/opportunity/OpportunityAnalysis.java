package com.careerpilot.analysis.opportunity;

import com.careerpilot.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Birleşik Dashboard analizinin AI'nin ürettiği (doğrulanmış) kısmı: CV stratejisi, proje önerileri, aksiyonlar.
 * Gereksinimler/puan {@code job_analysis}/{@code requirement}'ta; ağ eşleşmeleri her okumada hesaplanır.
 * Her analiz sürümü (profil/prompt/kural) ayrı satırdır; yalnızca aynı sürümün zorlanmış tekrarı yerinde güncellenir.
 */
@Entity
@Table(name = "opportunity_analysis")
public class OpportunityAnalysis extends BaseEntity {

    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;

    @Column(name = "job_posting_id", nullable = false, updatable = false)
    private Long jobPostingId;

    @Column(name = "job_analysis_id", nullable = false)
    private Long jobAnalysisId;

    @Column(name = "profile_version_hash", nullable = false, length = 64)
    private String profileVersionHash;

    @Column(name = "strategy_json", nullable = false, columnDefinition = "TEXT")
    private String strategyJson;

    @Column(name = "model_used", nullable = false, length = 100)
    private String modelUsed;

    @Column(name = "prompt_version", nullable = false, length = 20)
    private String promptVersion;

    @Column(name = "rules_version", length = 20)
    private String rulesVersion;

    @Column(name = "input_tokens")
    private Integer inputTokens;

    @Column(name = "output_tokens")
    private Integer outputTokens;

    @Column(name = "latency_ms")
    private Long latencyMs;

    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
    public Long getJobPostingId() { return jobPostingId; }
    public void setJobPostingId(Long jobPostingId) { this.jobPostingId = jobPostingId; }
    public Long getJobAnalysisId() { return jobAnalysisId; }
    public void setJobAnalysisId(Long jobAnalysisId) { this.jobAnalysisId = jobAnalysisId; }
    public String getProfileVersionHash() { return profileVersionHash; }
    public void setProfileVersionHash(String profileVersionHash) { this.profileVersionHash = profileVersionHash; }
    public String getStrategyJson() { return strategyJson; }
    public void setStrategyJson(String strategyJson) { this.strategyJson = strategyJson; }
    public String getModelUsed() { return modelUsed; }
    public void setModelUsed(String modelUsed) { this.modelUsed = modelUsed; }
    public String getPromptVersion() { return promptVersion; }
    public void setPromptVersion(String promptVersion) { this.promptVersion = promptVersion; }
    public String getRulesVersion() { return rulesVersion; }
    public void setRulesVersion(String rulesVersion) { this.rulesVersion = rulesVersion; }
    public Integer getInputTokens() { return inputTokens; }
    public void setInputTokens(Integer inputTokens) { this.inputTokens = inputTokens; }
    public Integer getOutputTokens() { return outputTokens; }
    public void setOutputTokens(Integer outputTokens) { this.outputTokens = outputTokens; }
    public Long getLatencyMs() { return latencyMs; }
    public void setLatencyMs(Long latencyMs) { this.latencyMs = latencyMs; }
}
