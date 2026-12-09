package com.careerpilot.job;

import com.careerpilot.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "job_posting")
public class JobPosting extends BaseEntity {

    /** Sahip kullanıcı (ADR-0006); servis katmanı her sorguda bu alana göre filtreler. */
    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;

    public Long getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(Long ownerId) {
        this.ownerId = ownerId;
    }

    @Column(name = "company", nullable = false, length = 150)
    private String company;

    @Column(name = "position", nullable = false, length = 150)
    private String position;

    @Column(name = "seniority", length = 50)
    private String seniority;

    @Column(name = "location", length = 150)
    private String location;

    @Enumerated(EnumType.STRING)
    @Column(name = "work_mode", length = 30)
    private WorkMode workMode;

    @Column(name = "url", length = 500)
    private String url;

    @Column(name = "full_text", columnDefinition = "TEXT", nullable = false)
    private String fullText;

    @Column(name = "salary", precision = 12, scale = 2)
    private BigDecimal salary;

    @Column(name = "deadline")
    private LocalDate deadline;

    @Enumerated(EnumType.STRING)
    @Column(name = "employment_type", length = 30)
    private com.careerpilot.profile.EmploymentType employmentType;

    @Column(name = "experience_requirements", columnDefinition = "TEXT")
    private String experienceRequirements;

    /** Teknoloji/yetkinlik adlarının JSON dizisi (önizleme/bağlam; puanlama değil). */
    @Column(name = "technical_requirements", columnDefinition = "TEXT")
    private String technicalRequirements;

    @Column(name = "source", length = 100)
    private String source;

    @Enumerated(EnumType.STRING)
    @Column(name = "import_origin", nullable = false, length = 20)
    private ImportOrigin importOrigin = ImportOrigin.MANUAL;

    @Column(name = "external_id", length = 200)
    private String externalId;

    /** true: Dashboard'dan analiz edilmiş ama kaydedilmemiş ilan (listelerde/takvimde görünmez, başvuru değildir). */
    @Column(name = "draft", nullable = false)
    private boolean draft;

    /** İlan metninin SHA-256'sı: aynı metnin yeniden analizinde mevcut kaydı bulmak için. */
    @Column(name = "content_hash", length = 64)
    private String contentHash;

    public boolean isDraft() { return draft; }
    public void setDraft(boolean draft) { this.draft = draft; }
    public String getContentHash() { return contentHash; }
    public void setContentHash(String contentHash) { this.contentHash = contentHash; }

    public com.careerpilot.profile.EmploymentType getEmploymentType() { return employmentType; }
    public void setEmploymentType(com.careerpilot.profile.EmploymentType employmentType) { this.employmentType = employmentType; }
    public String getExperienceRequirements() { return experienceRequirements; }
    public void setExperienceRequirements(String experienceRequirements) { this.experienceRequirements = experienceRequirements; }
    public String getTechnicalRequirements() { return technicalRequirements; }
    public void setTechnicalRequirements(String technicalRequirements) { this.technicalRequirements = technicalRequirements; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public ImportOrigin getImportOrigin() { return importOrigin; }
    public void setImportOrigin(ImportOrigin importOrigin) { this.importOrigin = importOrigin; }
    public String getExternalId() { return externalId; }
    public void setExternalId(String externalId) { this.externalId = externalId; }

    public String getCompany() {
        return company;
    }

    public void setCompany(String company) {
        this.company = company;
    }

    public String getPosition() {
        return position;
    }

    public void setPosition(String position) {
        this.position = position;
    }

    public String getSeniority() {
        return seniority;
    }

    public void setSeniority(String seniority) {
        this.seniority = seniority;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public WorkMode getWorkMode() {
        return workMode;
    }

    public void setWorkMode(WorkMode workMode) {
        this.workMode = workMode;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getFullText() {
        return fullText;
    }

    public void setFullText(String fullText) {
        this.fullText = fullText;
    }

    public BigDecimal getSalary() {
        return salary;
    }

    public void setSalary(BigDecimal salary) {
        this.salary = salary;
    }

    public LocalDate getDeadline() {
        return deadline;
    }

    public void setDeadline(LocalDate deadline) {
        this.deadline = deadline;
    }
}
