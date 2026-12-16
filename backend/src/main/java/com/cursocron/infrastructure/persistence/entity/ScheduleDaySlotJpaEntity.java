package com.cursocron.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "schedule_day_slots")
public class ScheduleDaySlotJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "schedule_id", nullable = false)
    private UUID scheduleId;

    @Column(name = "day_of_week", nullable = false)
    private short dayOfWeek;

    @Column(name = "position", nullable = false)
    private int position;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "crosses_midnight", nullable = false)
    private boolean crossesMidnight;

    @Column(name = "topic_id", nullable = false)
    private UUID topicId;

    protected ScheduleDaySlotJpaEntity() {
    }

    public ScheduleDaySlotJpaEntity(
            UUID id,
            UUID scheduleId,
            short dayOfWeek,
            int position,
            LocalTime startTime,
            LocalTime endTime,
            boolean crossesMidnight,
            UUID topicId
    ) {
        this.id = id;
        this.scheduleId = scheduleId;
        this.dayOfWeek = dayOfWeek;
        this.position = position;
        this.startTime = startTime;
        this.endTime = endTime;
        this.crossesMidnight = crossesMidnight;
        this.topicId = topicId;
    }

    public UUID getId() {
        return id;
    }

    public UUID getScheduleId() {
        return scheduleId;
    }

    public short getDayOfWeek() {
        return dayOfWeek;
    }

    public int getPosition() {
        return position;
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

    public UUID getTopicId() {
        return topicId;
    }
}

