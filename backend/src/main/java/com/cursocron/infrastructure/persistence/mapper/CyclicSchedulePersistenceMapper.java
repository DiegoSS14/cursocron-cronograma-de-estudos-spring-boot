package com.cursocron.infrastructure.persistence.mapper;

import com.cursocron.domain.model.CyclicSchedule;
import com.cursocron.domain.model.CyclicSchedule.CycleSlot;
import com.cursocron.domain.model.ScheduleCalendarException;
import com.cursocron.domain.model.ScheduleSlotWindow;
import com.cursocron.infrastructure.persistence.entity.CyclicScheduleJpaEntity;
import com.cursocron.infrastructure.persistence.entity.ScheduleCalendarExceptionJpaEntity;
import com.cursocron.infrastructure.persistence.entity.ScheduleCycleSlotJpaEntity;
import com.cursocron.infrastructure.persistence.entity.ScheduleSlotWindowJpaEntity;
import org.springframework.stereotype.Component;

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
                schedule.timezone().getId(),
                schedule.availableDaysMask(),
                schedule.slotsPerDay(),
                schedule.projectionHorizonDays(),
                schedule.createdAt(),
                schedule.updatedAt()
        );
    }

    public List<ScheduleCycleSlotJpaEntity> toCycleSlotEntities(CyclicSchedule schedule) {
        return schedule.cycleSlots().stream()
                .map(slot -> new ScheduleCycleSlotJpaEntity(
                        slot.id(),
                        schedule.id(),
                        slot.topicId(),
                        slot.slotOrder()
                ))
                .toList();
    }

    public List<ScheduleSlotWindowJpaEntity> toSlotWindowEntities(CyclicSchedule schedule) {
        return schedule.slotWindows().stream()
                .map(window -> new ScheduleSlotWindowJpaEntity(
                        window.id(),
                        schedule.id(),
                        window.slotIndex(),
                        window.startTime(),
                        window.endTime(),
                        window.crossesMidnight()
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
                        ex.reason()
                ))
                .toList();
    }

    public CyclicSchedule toDomain(
            CyclicScheduleJpaEntity entity,
            List<ScheduleCycleSlotJpaEntity> slotEntities,
            List<ScheduleSlotWindowJpaEntity> windowEntities,
            List<ScheduleCalendarExceptionJpaEntity> exceptionEntities
    ) {
        List<CycleSlot> cycleSlots = slotEntities.stream()
                .map(s -> new CycleSlot(s.getId(), s.getTopicId(), s.getSlotOrder()))
                .toList();

        List<ScheduleSlotWindow> slotWindows = windowEntities.stream()
                .map(w -> new ScheduleSlotWindow(
                        w.getId(),
                        w.getSlotIndex(),
                        w.getStartTime(),
                        w.getEndTime(),
                        w.isCrossesMidnight()
                ))
                .toList();

        List<ScheduleCalendarException> calendarExceptions = exceptionEntities.stream()
                .map(e -> new ScheduleCalendarException(
                        e.getId(),
                        e.getExceptionDate(),
                        e.getExceptionType(),
                        e.getReason()
                ))
                .toList();

        return new CyclicSchedule(
                entity.getId(),
                entity.getPlanId(),
                entity.getName(),
                entity.getStatus(),
                entity.getStartDate(),
                ZoneId.of(entity.getTimezone()),
                entity.getAvailableDaysMask(),
                entity.getSlotsPerDay(),
                entity.getProjectionHorizonDays(),
                cycleSlots,
                slotWindows,
                calendarExceptions,
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}

