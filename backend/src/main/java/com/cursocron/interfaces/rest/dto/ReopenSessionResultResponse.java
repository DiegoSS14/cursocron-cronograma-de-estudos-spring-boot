package com.cursocron.interfaces.rest.dto;

import com.cursocron.application.usecase.SessionExecutionService.ReopenSessionResultView;

public record ReopenSessionResultResponse(
        ScheduledSessionResponse session,
        StudyTopicResponse updatedTopic,
        PlanKpisResponse principalKpis,
        PlanKpisResponse consolidatedKpis
) {
    public static ReopenSessionResultResponse from(ReopenSessionResultView view) {
        return new ReopenSessionResultResponse(
                ScheduledSessionResponse.from(view.session()),
                StudyTopicResponse.from(view.updatedTopic()),
                PlanKpisResponse.from(view.principalKpis()),
                PlanKpisResponse.from(view.consolidatedKpis())
        );
    }
}
