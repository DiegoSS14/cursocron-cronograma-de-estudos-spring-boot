package com.cursocron.infrastructure.persistence.repository;

import com.cursocron.infrastructure.persistence.entity.ScheduleDaySlotJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ScheduleDaySlotSpringDataRepository extends JpaRepository<ScheduleDaySlotJpaEntity, UUID> {

    List<ScheduleDaySlotJpaEntity> findByScheduleIdOrderByDayOfWeekAscPositionAsc(UUID scheduleId);

    List<ScheduleDaySlotJpaEntity> findByScheduleIdInOrderByDayOfWeekAscPositionAsc(Collection<UUID> scheduleIds);

    void deleteByScheduleId(UUID scheduleId);
}

