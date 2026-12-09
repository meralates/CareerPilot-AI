package com.careerpilot.roadmap;

import com.careerpilot.analysis.AnalysisStatus;
import com.careerpilot.common.BaseEntity;
import com.careerpilot.profile.UserProfile;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * AI Career Roadmap üretimi (FR-07). Ay bazlı betimsel içerik (objective/prioritySkills/...)
 * doğrulanmış JSON olarak {@code content}'te tutulur; her ayın "practical tasks"ı ise ayrı,
 * sahici {@link RoadmapTask} satırlarıdır — kullanıcı bunları işaretleyebilsin, ilerleme yüzdesi
 * backend'de bu satırlardan deterministik hesaplansın diye (bkz. {@code RoadmapService}).
 * Önbellek/outdated/force-reanalysis deseni {@code JobAnalysis}/{@code Preparation} ile birebir
 * aynıdır (bkz. V6 migration).
 */
@Entity
@Table(name = "roadmap")
public class Roadmap extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_profile_id", nullable = false)
    private UserProfile userProfile;

    @Column(name = "target_role", nullable = false, length = 150)
    private String targetRole;

    @Column(name = "horizon_months", nullable = false)
    private int horizonMonths;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    @Column(name = "model_used", nullable = false, length = 100)
    private String modelUsed;

    @Column(name = "prompt_version", nullable = false, length = 20)
    private String promptVersion;

    @Column(name = "cache_key", nullable = false, length = 128)
    private String cacheKey;

    @Column(name = "profile_version_hash", length = 64)
    private String profileVersionHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private AnalysisStatus status;

    @Column(name = "outdated", nullable = false)
    private boolean outdated;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "input_tokens")
    private Integer inputTokens;

    @Column(name = "output_tokens")
    private Integer outputTokens;

    /** SUCCESS iken (AI) ay bazlı betimsel içeriğin; manuel roadmap'te null (practical tasks hariç) JSON serisi; FAILED iken null. */
    @Column(name = "content", columnDefinition = "TEXT")
    private String content;

    /** Üretimde (varsa) kullanılan Bulk Job Analysis ilan kimlikleri, virgülle ayrılmış. */
    @Column(name = "source_job_posting_ids", columnDefinition = "TEXT")
    private String sourceJobPostingIds;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "origin", nullable = false, length = 10)
    private RoadmapOrigin origin = RoadmapOrigin.AI;

    @Enumerated(EnumType.STRING)
    @Column(name = "lifecycle", nullable = false, length = 12)
    private RoadmapLifecycle lifecycle = RoadmapLifecycle.ACTIVE;

    @Column(name = "weekly_study_hours")
    private Integer weeklyStudyHours;

    @Column(name = "start_date")
    private java.time.LocalDate startDate;

    @Column(name = "personal_objectives", columnDefinition = "TEXT")
    private String personalObjectives;

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public RoadmapOrigin getOrigin() { return origin; }
    public void setOrigin(RoadmapOrigin origin) { this.origin = origin; }
    public RoadmapLifecycle getLifecycle() { return lifecycle; }
    public void setLifecycle(RoadmapLifecycle lifecycle) { this.lifecycle = lifecycle; }
    public Integer getWeeklyStudyHours() { return weeklyStudyHours; }
    public void setWeeklyStudyHours(Integer weeklyStudyHours) { this.weeklyStudyHours = weeklyStudyHours; }
    public java.time.LocalDate getStartDate() { return startDate; }
    public void setStartDate(java.time.LocalDate startDate) { this.startDate = startDate; }
    public String getPersonalObjectives() { return personalObjectives; }
    public void setPersonalObjectives(String personalObjectives) { this.personalObjectives = personalObjectives; }

    public UserProfile getUserProfile() {
        return userProfile;
    }

    public void setUserProfile(UserProfile userProfile) {
        this.userProfile = userProfile;
    }

    public String getTargetRole() {
        return targetRole;
    }

    public void setTargetRole(String targetRole) {
        this.targetRole = targetRole;
    }

    public int getHorizonMonths() {
        return horizonMonths;
    }

    public void setHorizonMonths(int horizonMonths) {
        this.horizonMonths = horizonMonths;
    }

    public Instant getGeneratedAt() {
        return generatedAt;
    }

    public void setGeneratedAt(Instant generatedAt) {
        this.generatedAt = generatedAt;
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

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getSourceJobPostingIds() {
        return sourceJobPostingIds;
    }

    public void setSourceJobPostingIds(String sourceJobPostingIds) {
        this.sourceJobPostingIds = sourceJobPostingIds;
    }
}
