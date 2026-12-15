package com.cursocron.infrastructure.persistence.repository;

import com.cursocron.domain.model.ScheduleStatus;
import com.cursocron.infrastructure.persistence.entity.CyclicScheduleJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CyclicScheduleSpringDataRepository extends JpaRepository<CyclicScheduleJpaEntity, UUID> {

    List<CyclicScheduleJpaEntity> findAllByOrderByCreatedAtDesc();

    List<CyclicScheduleJpaEntity> findByPlanIdOrderByCreatedAtDesc(UUID planId);

    List<CyclicScheduleJpaEntity> findByStatusOrderByCreatedAtDesc(ScheduleStatus status);

    List<CyclicScheduleJpaEntity> findByPlanIdAndStatusOrderByCreatedAtDesc(UUID planId, ScheduleStatus status);
}

