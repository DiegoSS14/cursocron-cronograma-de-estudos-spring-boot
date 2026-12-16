package com.cursocron.interfaces.rest.dto;

import com.cursocron.application.usecase.CyclicScheduleManagementService.ScheduleSummaryView;
import com.cursocron.domain.model.CyclicSchedule;
import com.cursocron.domain.model.ScheduleStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record CyclicScheduleResponse(
        UUID id,
        UUID planId,
        String planTitle,
        String name,
        ScheduleStatus status,
        LocalDate startDate,
        LocalDate endDate,
        String timezone,
        int weeklySlotsCount,
        List<String> warnings
) {
    public static CyclicScheduleResponse from(ScheduleSummaryView view) {
        CyclicSchedule s = view.schedule();
        return new CyclicScheduleResponse(
                s.id(),
                s.planId(),
                view.planTitle(),
                s.name(),
                s.status(),
                s.startDate(),
                s.endDate(),
                s.timezone().getId(),
                view.weeklySlotsCount(),
                view.warnings() == null ? List.of() : List.copyOf(view.warnings())
        );
    }
}
