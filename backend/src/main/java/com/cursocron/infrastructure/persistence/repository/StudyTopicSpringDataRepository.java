package com.cursocron.infrastructure.persistence.repository;

import com.cursocron.domain.model.ParetoBlock;
import com.cursocron.infrastructure.persistence.entity.StudyTopicJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface StudyTopicSpringDataRepository extends JpaRepository<StudyTopicJpaEntity, UUID> {

    List<StudyTopicJpaEntity> findByPlanIdOrderByDisplayOrderAscCreatedAtAsc(UUID planId);

    List<StudyTopicJpaEntity> findByPlanIdAndBlockOrderByDisplayOrderAscCreatedAtAsc(UUID planId, ParetoBlock block);

    @Query("SELECT COALESCE(MAX(t.displayOrder), -1) FROM StudyTopicJpaEntity t WHERE t.planId = :planId AND t.block = :block")
    int findMaxDisplayOrder(@Param("planId") UUID planId, @Param("block") ParetoBlock block);
}

