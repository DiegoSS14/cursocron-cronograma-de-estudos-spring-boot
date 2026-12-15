package com.cursocron.infrastructure.persistence.entity;

import com.cursocron.domain.model.ParetoBlock;
import com.cursocron.domain.model.TopicPriority;
import com.cursocron.domain.model.TopicStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "study_topics")
public class StudyTopicJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "plan_id", nullable = false)
    private UUID planId;

    @Enumerated(EnumType.STRING)
    @Column(name = "block", nullable = false, length = 20)
    private ParetoBlock block;

    @Column(name = "subject", nullable = false, length = 120)
    private String subject;

    @Column(name = "title", nullable = false, length = 240)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 10)
    private TopicPriority priority;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Column(name = "recommended_action", nullable = false, columnDefinition = "TEXT")
    private String recommendedAction;

    @Column(name = "question_goal", nullable = false)
    private int questionGoal;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TopicStatus status;

    @Column(name = "archived", nullable = false)
    private boolean archived;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected StudyTopicJpaEntity() {
    }

    public StudyTopicJpaEntity(
            UUID id,
            UUID planId,
            ParetoBlock block,
            String subject,
            String title,
            TopicPriority priority,
            int displayOrder,
            String recommendedAction,
            int questionGoal,
            TopicStatus status,
            boolean archived,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
        this.id = id;
        this.planId = planId;
        this.block = block;
        this.subject = subject;
        this.title = title;
        this.priority = priority;
        this.displayOrder = displayOrder;
        this.recommendedAction = recommendedAction;
        this.questionGoal = questionGoal;
        this.status = status;
        this.archived = archived;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getPlanId() {
        return planId;
    }

    public ParetoBlock getBlock() {
        return block;
    }

    public String getSubject() {
        return subject;
    }

    public String getTitle() {
        return title;
    }

    public TopicPriority getPriority() {
        return priority;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public String getRecommendedAction() {
        return recommendedAction;
    }

    public int getQuestionGoal() {
        return questionGoal;
    }

    public TopicStatus getStatus() {
        return status;
    }

    public boolean isArchived() {
        return archived;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}

