package com.cursocron.infrastructure.persistence.repository;

import com.cursocron.infrastructure.persistence.entity.ScheduleCycleSlotJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ScheduleCycleSlotSpringDataRepository extends JpaRepository<ScheduleCycleSlotJpaEntity, UUID> {

    List<ScheduleCycleSlotJpaEntity> findByScheduleIdOrderBySlotOrderAsc(UUID scheduleId);

    List<ScheduleCycleSlotJpaEntity> findByScheduleIdInOrderBySlotOrderAsc(Collection<UUID> scheduleIds);

    void deleteByScheduleId(UUID scheduleId);
}

