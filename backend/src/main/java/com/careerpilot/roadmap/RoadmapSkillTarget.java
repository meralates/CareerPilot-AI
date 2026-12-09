package com.careerpilot.roadmap;

import com.careerpilot.common.BaseEntity;
import com.careerpilot.profile.Skill;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Kullanıcının bu roadmap'te geliştirmeyi seçtiği yetkinlik ve istediği seviye. */
@Entity
@Table(name = "roadmap_skill_target")
public class RoadmapSkillTarget extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "roadmap_id", nullable = false)
    private Roadmap roadmap;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "skill_id")
    private Skill skill;

    @Column(name = "skill_name", nullable = false, length = 100)
    private String skillName;

    @Column(name = "desired_level")
    private Short desiredLevel;

    public Roadmap getRoadmap() { return roadmap; }
    public void setRoadmap(Roadmap roadmap) { this.roadmap = roadmap; }
    public Skill getSkill() { return skill; }
    public void setSkill(Skill skill) { this.skill = skill; }
    public String getSkillName() { return skillName; }
    public void setSkillName(String skillName) { this.skillName = skillName; }
    public Short getDesiredLevel() { return desiredLevel; }
    public void setDesiredLevel(Short desiredLevel) { this.desiredLevel = desiredLevel; }
}
