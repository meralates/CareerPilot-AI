package com.careerpilot.roadmap;

import com.careerpilot.common.BaseEntity;
import com.careerpilot.profile.Project;
import com.careerpilot.profile.Skill;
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
@Table(name = "roadmap_task")
public class RoadmapTask extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "roadmap_id", nullable = false)
    private Roadmap roadmap;

    @Column(name = "month_index", nullable = false)
    private int monthIndex;

    @Column(name = "topic", nullable = false, length = 300)
    private String topic;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private RoadmapTaskStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "linked_skill_id")
    private Skill linkedSkill;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "linked_project_id")
    private Project linkedProject;

    /** Career Calendar'ın "öğrenme hedefleri" olarak otomatik gösterdiği tarih (varsa). */
    @Column(name = "due_date")
    private LocalDate dueDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "topic_id")
    private RoadmapTopic topicGroup;

    /** Ay içindeki hafta (1-5); null = haftaya atanmamış. */
    @Column(name = "week_index")
    private Integer weekIndex;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 10)
    private TaskPriority priority = TaskPriority.MEDIUM;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(name = "origin", nullable = false, length = 10)
    private RoadmapOrigin origin = RoadmapOrigin.AI;

    /** Kullanıcı düzenledi/taşıdı: AI yeniden üretimi bu görevi asla ezmez. */
    @Column(name = "user_modified", nullable = false)
    private boolean userModified;

    @Column(name = "completed_at")
    private java.time.Instant completedAt;

    public RoadmapTopic getTopicGroup() { return topicGroup; }
    public void setTopicGroup(RoadmapTopic topicGroup) { this.topicGroup = topicGroup; }
    public Integer getWeekIndex() { return weekIndex; }
    public void setWeekIndex(Integer weekIndex) { this.weekIndex = weekIndex; }
    public TaskPriority getPriority() { return priority; }
    public void setPriority(TaskPriority priority) { this.priority = priority; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public RoadmapOrigin getOrigin() { return origin; }
    public void setOrigin(RoadmapOrigin origin) { this.origin = origin; }
    public boolean isUserModified() { return userModified; }
    public void setUserModified(boolean userModified) { this.userModified = userModified; }
    public java.time.Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(java.time.Instant completedAt) { this.completedAt = completedAt; }

    public Roadmap getRoadmap() {
        return roadmap;
    }

    public void setRoadmap(Roadmap roadmap) {
        this.roadmap = roadmap;
    }

    public int getMonthIndex() {
        return monthIndex;
    }

    public void setMonthIndex(int monthIndex) {
        this.monthIndex = monthIndex;
    }

    public String getTopic() {
        return topic;
    }

    public void setTopic(String topic) {
        this.topic = topic;
    }

    public RoadmapTaskStatus getStatus() {
        return status;
    }

    public void setStatus(RoadmapTaskStatus status) {
        this.status = status;
    }

    public Skill getLinkedSkill() {
        return linkedSkill;
    }

    public void setLinkedSkill(Skill linkedSkill) {
        this.linkedSkill = linkedSkill;
    }

    public Project getLinkedProject() {
        return linkedProject;
    }

    public void setLinkedProject(Project linkedProject) {
        this.linkedProject = linkedProject;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }
}
