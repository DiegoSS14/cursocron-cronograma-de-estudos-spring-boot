package com.cursocron.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "schedule_cycle_slots")
public class ScheduleCycleSlotJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "schedule_id", nullable = false)
    private UUID scheduleId;

    @Column(name = "topic_id", nullable = false)
    private UUID topicId;

    @Column(name = "slot_order", nullable = false)
    private int slotOrder;

    protected ScheduleCycleSlotJpaEntity() {
    }

    public ScheduleCycleSlotJpaEntity(UUID id, UUID scheduleId, UUID topicId, int slotOrder) {
        this.id = id;
        this.scheduleId = scheduleId;
        this.topicId = topicId;
        this.slotOrder = slotOrder;
    }

    public UUID getId() {
        return id;
    }

    public UUID getScheduleId() {
        return scheduleId;
    }

    public UUID getTopicId() {
        return topicId;
    }

    public int getSlotOrder() {
        return slotOrder;
    }
}

