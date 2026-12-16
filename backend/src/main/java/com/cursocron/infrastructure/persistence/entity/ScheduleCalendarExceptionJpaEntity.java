package com.cursocron.infrastructure.persistence.entity;

import com.cursocron.domain.model.CalendarExceptionType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "schedule_calendar_exceptions")
public class ScheduleCalendarExceptionJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "schedule_id", nullable = false)
    private UUID scheduleId;

    @Column(name = "exception_date", nullable = false)
    private LocalDate exceptionDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "exception_type", nullable = false, length = 16)
    private CalendarExceptionType exceptionType;

    @Column(name = "reason", length = 160)
    private String reason;

    @Column(name = "source_day_of_week")
    private Short sourceDayOfWeek;

    protected ScheduleCalendarExceptionJpaEntity() {
    }

    public ScheduleCalendarExceptionJpaEntity(
            UUID id,
            UUID scheduleId,
            LocalDate exceptionDate,
            CalendarExceptionType exceptionType,
            String reason,
            Short sourceDayOfWeek
    ) {
        this.id = id;
        this.scheduleId = scheduleId;
        this.exceptionDate = exceptionDate;
        this.exceptionType = exceptionType;
        this.reason = reason;
        this.sourceDayOfWeek = sourceDayOfWeek;
    }

    public UUID getId() {
        return id;
    }

    public UUID getScheduleId() {
        return scheduleId;
    }

    public LocalDate getExceptionDate() {
        return exceptionDate;
    }

    public CalendarExceptionType getExceptionType() {
        return exceptionType;
    }

    public String getReason() {
        return reason;
    }

    public Short getSourceDayOfWeek() {
        return sourceDayOfWeek;
    }
}
