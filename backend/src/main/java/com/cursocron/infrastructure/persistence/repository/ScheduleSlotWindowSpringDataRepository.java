package com.cursocron.infrastructure.persistence.repository;

import com.cursocron.infrastructure.persistence.entity.ScheduleSlotWindowJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ScheduleSlotWindowSpringDataRepository extends JpaRepository<ScheduleSlotWindowJpaEntity, UUID> {

    List<ScheduleSlotWindowJpaEntity> findByScheduleIdOrderBySlotIndexAsc(UUID scheduleId);

    List<ScheduleSlotWindowJpaEntity> findByScheduleIdInOrderBySlotIndexAsc(Collection<UUID> scheduleIds);

    void deleteByScheduleId(UUID scheduleId);
}

