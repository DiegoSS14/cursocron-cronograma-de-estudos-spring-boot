package com.cursocron.infrastructure.persistence.repository;

import com.cursocron.domain.model.PlanStatus;
import com.cursocron.infrastructure.persistence.entity.StudyPlanJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StudyPlanSpringDataRepository extends JpaRepository<StudyPlanJpaEntity, UUID> {

    List<StudyPlanJpaEntity> findAllByOrderByCreatedAtDesc();

    List<StudyPlanJpaEntity> findByStatusOrderByCreatedAtDesc(PlanStatus status);
}

