package com.cursocron.interfaces.rest.dto;

import com.cursocron.application.usecase.TodayDashboardService.TodayDashboardView;

import java.time.LocalDate;
import java.util.List;

public record TodayDashboardResponse(
        LocalDate referenceDate,
        String timezone,
        StudyPlanSummaryResponse activePlan,
        PlanKpisResponse kpis,
        List<CyclicScheduleResponse> activeSchedules,
        List<ScheduledSessionResponse> overdueSessions,
        List<ScheduledSessionResponse> todaySessions,
        ScheduledSessionResponse nextUpcomingSession
) {
    public static TodayDashboardResponse from(TodayDashboardView view) {
        return new TodayDashboardResponse(
                view.referenceDate(),
                view.timezone(),
                view.activePlan() != null ? StudyPlanSummaryResponse.from(view.activePlan()) : null,
                view.kpis() != null ? PlanKpisResponse.from(view.kpis()) : null,
                view.activeSchedules().stream().map(CyclicScheduleResponse::from).toList(),
                view.overdueSessions().stream().map(ScheduledSessionResponse::from).toList(),
                view.todaySessions().stream().map(ScheduledSessionResponse::from).toList(),
                view.nextUpcomingSession() != null
                        ? ScheduledSessionResponse.from(view.nextUpcomingSession())
                        : null
        );
    }
}

