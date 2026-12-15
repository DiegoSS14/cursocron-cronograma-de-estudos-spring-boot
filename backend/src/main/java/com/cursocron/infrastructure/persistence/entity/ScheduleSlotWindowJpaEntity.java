package com.cursocron.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "schedule_slot_windows")
public class ScheduleSlotWindowJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "schedule_id", nullable = false)
    private UUID scheduleId;

    @Column(name = "slot_index", nullable = false)
    private int slotIndex;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "crosses_midnight", nullable = false)
    private boolean crossesMidnight;

    protected ScheduleSlotWindowJpaEntity() {
    }

    public ScheduleSlotWindowJpaEntity(
            UUID id,
            UUID scheduleId,
            int slotIndex,
            LocalTime startTime,
            LocalTime endTime,
            boolean crossesMidnight
    ) {
        this.id = id;
        this.scheduleId = scheduleId;
        this.slotIndex = slotIndex;
        this.startTime = startTime;
        this.endTime = endTime;
        this.crossesMidnight = crossesMidnight;
    }

    public UUID getId() {
        return id;
    }

    public UUID getScheduleId() {
        return scheduleId;
    }

    public int getSlotIndex() {
        return slotIndex;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public boolean isCrossesMidnight() {
        return crossesMidnight;
    }
}

