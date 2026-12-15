package com.cursocron.infrastructure.persistence.repository;

import com.cursocron.infrastructure.persistence.entity.ScheduleCalendarExceptionJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ScheduleCalendarExceptionSpringDataRepository
        extends JpaRepository<ScheduleCalendarExceptionJpaEntity, UUID> {

    List<ScheduleCalendarExceptionJpaEntity> findByScheduleIdOrderByExceptionDateAsc(UUID scheduleId);

    List<ScheduleCalendarExceptionJpaEntity> findByScheduleIdInOrderByExceptionDateAsc(Collection<UUID> scheduleIds);

    void deleteByScheduleId(UUID scheduleId);
}

