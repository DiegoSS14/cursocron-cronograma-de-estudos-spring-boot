package com.cursocron.interfaces.rest.dto;

import com.cursocron.application.usecase.CyclicScheduleManagementService.ScheduleDetailView;
import com.cursocron.application.usecase.CyclicScheduleManagementService.WeekDaySlotsDetailView;
import com.cursocron.domain.model.CyclicSchedule;
import com.cursocron.domain.model.ScheduleCalendarException;
import com.cursocron.domain.model.ScheduleStatus;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public record CyclicScheduleDetailResponse(
        UUID id,
        UUID planId,
        String planTitle,
        String name,
        ScheduleStatus status,
        LocalDate startDate,
        LocalDate endDate,
        String timezone,
        int weeklySlotsCount,
        List<WeekDaySlotsResponseDto> weekDays,
        List<CalendarExceptionDto> calendarExceptions,
        List<String> warnings
) {
    public record WeekDaySlotsResponseDto(
            DayOfWeek dayOfWeek,
            List<DaySlotResponseDto> slots
    ) {
        public static WeekDaySlotsResponseDto from(WeekDaySlotsDetailView view) {
            return new WeekDaySlotsResponseDto(
                    view.dayOfWeek(),
                    view.slots().stream().map(DaySlotResponseDto::from).toList()
            );
        }
    }

    public static CyclicScheduleDetailResponse from(ScheduleDetailView view) {
        CyclicSchedule s = view.schedule();
        List<WeekDaySlotsResponseDto> weekDays = view.weekDays().stream()
                .map(WeekDaySlotsResponseDto::from)
                .toList();
        List<CalendarExceptionDto> exceptions = s.calendarExceptions().stream()
                .sorted(Comparator.comparing(ScheduleCalendarException::exceptionDate))
                .map(CalendarExceptionDto::from)
                .toList();

        return new CyclicScheduleDetailResponse(
                s.id(),
                s.planId(),
                view.planTitle(),
                s.name(),
                s.status(),
                s.startDate(),
                s.endDate(),
                s.timezone().getId(),
                view.weeklySlotsCount(),
                weekDays,
                exceptions,
                view.warnings() == null ? List.of() : List.copyOf(view.warnings())
        );
    }
}
