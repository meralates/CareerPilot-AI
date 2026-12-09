package com.careerpilot.profile;

import com.careerpilot.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "skill", uniqueConstraints = {
        @jakarta.persistence.UniqueConstraint(name = "uq_skill_profile_name", columnNames = {"user_profile_id", "name"})
})
public class Skill extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_profile_id", nullable = false)
    private UserProfile userProfile;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "category", length = 100)
    private String category;

    /** 0 (Not Started) .. 5 (Expert) — bkz. proje dokümanı FR-12. */
    @Column(name = "current_level", nullable = false)
    private short currentLevel;

    @Column(name = "target_level", nullable = false)
    private short targetLevel;

    @Enumerated(EnumType.STRING)
    @Column(name = "learning_status", nullable = false, length = 20)
    private LearningStatus learningStatus;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "learning_goal", columnDefinition = "TEXT")
    private String learningGoal;

    @Column(name = "target_date")
    private LocalDate targetDate;

    /** true ise bu yetkinlik için kullanıcı açıkça bir öğrenme hedefi oluşturmuştur (V8). */
    @Column(name = "is_learning_goal", nullable = false)
    private boolean learningGoalActive;

    public boolean isLearningGoalActive() {
        return learningGoalActive;
    }

    public void setLearningGoalActive(boolean learningGoalActive) {
        this.learningGoalActive = learningGoalActive;
    }

    public UserProfile getUserProfile() {
        return userProfile;
    }

    public void setUserProfile(UserProfile userProfile) {
        this.userProfile = userProfile;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public short getCurrentLevel() {
        return currentLevel;
    }

    public void setCurrentLevel(short currentLevel) {
        this.currentLevel = currentLevel;
    }

    public short getTargetLevel() {
        return targetLevel;
    }

    public void setTargetLevel(short targetLevel) {
        this.targetLevel = targetLevel;
    }

    public LearningStatus getLearningStatus() {
        return learningStatus;
    }

    public void setLearningStatus(LearningStatus learningStatus) {
        this.learningStatus = learningStatus;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getLearningGoal() {
        return learningGoal;
    }

    public void setLearningGoal(String learningGoal) {
        this.learningGoal = learningGoal;
    }

    public LocalDate getTargetDate() {
        return targetDate;
    }

    public void setTargetDate(LocalDate targetDate) {
        this.targetDate = targetDate;
    }
}
