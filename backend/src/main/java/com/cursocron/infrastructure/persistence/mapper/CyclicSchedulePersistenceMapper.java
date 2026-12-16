package com.cursocron.infrastructure.persistence.mapper;

import com.cursocron.domain.model.CyclicSchedule;
import com.cursocron.domain.model.DaySlot;
import com.cursocron.domain.model.ScheduleCalendarException;
import com.cursocron.infrastructure.persistence.entity.CyclicScheduleJpaEntity;
import com.cursocron.infrastructure.persistence.entity.ScheduleCalendarExceptionJpaEntity;
import com.cursocron.infrastructure.persistence.entity.ScheduleDaySlotJpaEntity;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.ZoneId;
import java.util.List;

@Component
public class CyclicSchedulePersistenceMapper {

    public CyclicScheduleJpaEntity toEntity(CyclicSchedule schedule) {
        return new CyclicScheduleJpaEntity(
                schedule.id(),
                schedule.planId(),
                schedule.name(),
                schedule.status(),
                schedule.startDate(),
                schedule.endDate(),
                schedule.timezone().getId(),
                schedule.createdAt(),
                schedule.updatedAt()
        );
    }

    public List<ScheduleDaySlotJpaEntity> toDaySlotEntities(CyclicSchedule schedule) {
        return schedule.daySlots().stream()
                .map(slot -> new ScheduleDaySlotJpaEntity(
                        slot.id(),
                        schedule.id(),
                        (short) slot.dayOfWeek().getValue(),
                        slot.position(),
                        slot.startTime(),
                        slot.endTime(),
                        slot.crossesMidnight(),
                        slot.topicId()
                ))
                .toList();
    }

    public List<ScheduleCalendarExceptionJpaEntity> toCalendarExceptionEntities(CyclicSchedule schedule) {
        return schedule.calendarExceptions().stream()
                .map(ex -> new ScheduleCalendarExceptionJpaEntity(
                        ex.id(),
                        schedule.id(),
                        ex.exceptionDate(),
                        ex.exceptionType(),
                        ex.reason(),
                        ex.sourceDayOfWeek() != null ? (short) ex.sourceDayOfWeek().getValue() : null
                ))
                .toList();
    }

    public CyclicSchedule toDomain(
            CyclicScheduleJpaEntity entity,
            List<ScheduleDaySlotJpaEntity> daySlotEntities,
            List<ScheduleCalendarExceptionJpaEntity> exceptionEntities
    ) {
        List<DaySlot> daySlots = daySlotEntities.stream()
                .map(s -> new DaySlot(
                        s.getId(),
                        DayOfWeek.of(s.getDayOfWeek()),
                        s.getPosition(),
                        s.getStartTime(),
                        s.getEndTime(),
                        s.isCrossesMidnight(),
                        s.getTopicId()
                ))
                .toList();

        List<ScheduleCalendarException> calendarExceptions = exceptionEntities.stream()
                .map(e -> new ScheduleCalendarException(
                        e.getId(),
                        e.getExceptionDate(),
                        e.getExceptionType(),
                        e.getReason(),
                        e.getSourceDayOfWeek() != null ? DayOfWeek.of(e.getSourceDayOfWeek()) : null
                ))
                .toList();

        return new CyclicSchedule(
                entity.getId(),
                entity.getPlanId(),
                entity.getName(),
                entity.getStatus(),
                entity.getStartDate(),
                entity.getEndDate(),
                ZoneId.of(entity.getTimezone()),
                daySlots,
                calendarExceptions,
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
