package com.cursocron.interfaces.rest.dto;

import com.cursocron.application.usecase.CyclicScheduleManagementService.ScheduleSummaryView;
import com.cursocron.domain.model.CyclicSchedule;
import com.cursocron.domain.model.ScheduleStatus;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public record CyclicScheduleResponse(
        UUID id,
        UUID planId,
        String planTitle,
        String name,
        ScheduleStatus status,
        LocalDate startDate,
        String timezone,
        List<DayOfWeek> availableDaysOfWeek,
        int slotsPerDay,
        int activeSlotsCount
) {
    public static CyclicScheduleResponse from(ScheduleSummaryView view) {
        CyclicSchedule s = view.schedule();
        List<DayOfWeek> sortedDays = s.availableDaysOfWeek().stream()
                .sorted(Comparator.comparingInt(DayOfWeek::getValue))
                .toList();
        return new CyclicScheduleResponse(
                s.id(),
                s.planId(),
                view.planTitle(),
                s.name(),
                s.status(),
                s.startDate(),
                s.timezone().getId(),
                sortedDays,
                s.slotsPerDay(),
                view.activeSlotsCount()
        );
    }
}

