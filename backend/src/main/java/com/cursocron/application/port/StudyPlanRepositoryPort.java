package com.cursocron.application.port;

import com.cursocron.domain.model.PlanStatus;
import com.cursocron.domain.model.StudyPlan;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StudyPlanRepositoryPort {

    StudyPlan save(StudyPlan plan);

    Optional<StudyPlan> findById(UUID planId);

    List<StudyPlan> findAllOrderByCreatedAtDesc();

    List<StudyPlan> findByStatusOrderByCreatedAtDesc(PlanStatus status);

    boolean existsById(UUID planId);

    boolean hasExecutionHistory(UUID planId);

    void deleteById(UUID planId);
}

