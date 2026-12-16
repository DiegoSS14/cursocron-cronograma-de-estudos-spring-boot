package com.cursocron.interfaces.rest.dto;

import com.cursocron.application.usecase.SessionExecutionService.MissSessionResultView;
import com.cursocron.domain.model.RescheduleStrategy;

import java.util.List;
import java.util.UUID;

public record MissSessionResultResponse(
        ExecutionLogResponse executionLog,
        RescheduleStrategy strategyApplied,
        UUID affectedScheduleId,
        List<ScheduledSessionResponse> rescheduledSessions,
        int unplacedCount,
        boolean noSlotAvailable
) {
    public static MissSessionResultResponse from(MissSessionResultView view) {
        return new MissSessionResultResponse(
                ExecutionLogResponse.from(view.executionLog()),
                view.strategyApplied(),
                view.affectedScheduleId(),
                view.rescheduledSessions().stream()
                        .map(ScheduledSessionResponse::from)
                        .toList(),
                view.unplacedCount(),
                view.noSlotAvailable()
        );
    }
}
