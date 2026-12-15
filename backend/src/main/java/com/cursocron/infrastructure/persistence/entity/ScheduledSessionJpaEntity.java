package com.cursocron.infrastructure.persistence.entity;

import com.cursocron.domain.model.SessionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "scheduled_sessions")
public class ScheduledSessionJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "plan_id", nullable = false)
    private UUID planId;

    @Column(name = "schedule_id", nullable = false)
    private UUID scheduleId;

    @Column(name = "topic_id", nullable = false)
    private UUID topicId;

    @Column(name = "scheduled_date", nullable = false)
    private LocalDate scheduledDate;

    @Column(name = "slot_index", nullable = false)
    private int slotIndex;

    @Column(name = "planned_start_at", nullable = false)
    private OffsetDateTime plannedStartAt;

    @Column(name = "planned_end_at", nullable = false)
    private OffsetDateTime plannedEndAt;

    @Column(name = "cycle_round", nullable = false)
    private int cycleRound;

    @Column(name = "cycle_position", nullable = false)
    private int cyclePosition;

    @Column(name = "is_reabsorbed", nullable = false)
    private boolean isReabsorbed;

    @Column(name = "reabsorbed_order")
    private Integer reabsorbedOrder;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SessionStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected ScheduledSessionJpaEntity() {
    }

    public ScheduledSessionJpaEntity(
            UUID id,
            UUID planId,
            UUID scheduleId,
            UUID topicId,
            LocalDate scheduledDate,
            int slotIndex,
            OffsetDateTime plannedStartAt,
            OffsetDateTime plannedEndAt,
            int cycleRound,
            int cyclePosition,
            boolean isReabsorbed,
            Integer reabsorbedOrder,
            SessionStatus status,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
        this.id = id;
        this.planId = planId;
        this.scheduleId = scheduleId;
        this.topicId = topicId;
        this.scheduledDate = scheduledDate;
        this.slotIndex = slotIndex;
        this.plannedStartAt = plannedStartAt;
        this.plannedEndAt = plannedEndAt;
        this.cycleRound = cycleRound;
        this.cyclePosition = cyclePosition;
        this.isReabsorbed = isReabsorbed;
        this.reabsorbedOrder = reabsorbedOrder;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getPlanId() {
        return planId;
    }

    public UUID getScheduleId() {
        return scheduleId;
    }

    public UUID getTopicId() {
        return topicId;
    }

    public LocalDate getScheduledDate() {
        return scheduledDate;
    }

    public int getSlotIndex() {
        return slotIndex;
    }

    public OffsetDateTime getPlannedStartAt() {
        return plannedStartAt;
    }

    public OffsetDateTime getPlannedEndAt() {
        return plannedEndAt;
    }

    public int getCycleRound() {
        return cycleRound;
    }

    public int getCyclePosition() {
        return cyclePosition;
    }

    public boolean isReabsorbed() {
        return isReabsorbed;
    }

    public Integer getReabsorbedOrder() {
        return reabsorbedOrder;
    }

    public SessionStatus getStatus() {
        return status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}

