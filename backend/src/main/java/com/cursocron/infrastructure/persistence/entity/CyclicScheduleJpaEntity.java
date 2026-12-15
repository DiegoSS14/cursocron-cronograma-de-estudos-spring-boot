package com.cursocron.infrastructure.persistence.entity;

import com.cursocron.domain.model.ScheduleStatus;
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
@Table(name = "cyclic_schedules")
public class CyclicScheduleJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "plan_id", nullable = false)
    private UUID planId;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ScheduleStatus status;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "timezone", nullable = false, length = 64)
    private String timezone;

    @Column(name = "available_days_mask", nullable = false)
    private short availableDaysMask;

    @Column(name = "slots_per_day", nullable = false)
    private int slotsPerDay;

    @Column(name = "projection_horizon_days", nullable = false)
    private int projectionHorizonDays;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected CyclicScheduleJpaEntity() {
    }

    public CyclicScheduleJpaEntity(
            UUID id,
            UUID planId,
            String name,
            ScheduleStatus status,
            LocalDate startDate,
            String timezone,
            short availableDaysMask,
            int slotsPerDay,
            int projectionHorizonDays,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
        this.id = id;
        this.planId = planId;
        this.name = name;
        this.status = status;
        this.startDate = startDate;
        this.timezone = timezone;
        this.availableDaysMask = availableDaysMask;
        this.slotsPerDay = slotsPerDay;
        this.projectionHorizonDays = projectionHorizonDays;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getPlanId() {
        return planId;
    }

    public String getName() {
        return name;
    }

    public ScheduleStatus getStatus() {
        return status;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public String getTimezone() {
        return timezone;
    }

    public short getAvailableDaysMask() {
        return availableDaysMask;
    }

    public int getSlotsPerDay() {
        return slotsPerDay;
    }

    public int getProjectionHorizonDays() {
        return projectionHorizonDays;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}

