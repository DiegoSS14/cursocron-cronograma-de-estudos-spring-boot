package com.cursocron.application.port;

import com.cursocron.domain.model.CyclicSchedule;
import com.cursocron.domain.model.ScheduleStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CyclicScheduleRepositoryPort {

    CyclicSchedule save(CyclicSchedule schedule);

    Optional<CyclicSchedule> findById(UUID scheduleId);

    List<CyclicSchedule> findAll(UUID planId, ScheduleStatus status);

    List<CyclicSchedule> findActiveByPlanId(UUID planId);

    List<CyclicSchedule> findAllActive();

    boolean hasExecutionHistory(UUID scheduleId);

    void deleteById(UUID scheduleId);
}

