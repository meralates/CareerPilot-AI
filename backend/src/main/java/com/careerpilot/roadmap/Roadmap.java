package com.careerpilot.roadmap;

import com.careerpilot.common.BaseEntity;
import com.careerpilot.profile.UserProfile;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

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
}
