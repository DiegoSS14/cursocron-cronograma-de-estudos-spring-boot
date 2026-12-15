package com.cursocron.interfaces.rest.dto;

import com.cursocron.application.usecase.SessionExecutionService.CheckInResultView;

public record CheckInResultResponse(
        ExecutionLogResponse executionLog,
        StudyTopicResponse updatedTopic,
        PlanKpisResponse principalKpis,
        PlanKpisResponse consolidatedKpis
) {
    public static CheckInResultResponse from(CheckInResultView view) {
        return new CheckInResultResponse(
                ExecutionLogResponse.from(view.executionLog()),
                StudyTopicResponse.from(view.updatedTopic()),
                PlanKpisResponse.from(view.principalKpis()),
                PlanKpisResponse.from(view.consolidatedKpis())
        );
    }
}

