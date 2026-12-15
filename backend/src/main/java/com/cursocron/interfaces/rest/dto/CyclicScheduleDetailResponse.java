package com.cursocron.interfaces.rest.dto;

import com.cursocron.application.usecase.CyclicScheduleManagementService.CycleSlotDetailView;
import com.cursocron.application.usecase.CyclicScheduleManagementService.ScheduleDetailView;
import com.cursocron.domain.model.CyclicSchedule;
import com.cursocron.domain.model.ParetoBlock;
import com.cursocron.domain.model.ScheduleStatus;
import com.cursocron.domain.model.TopicPriority;
import com.cursocron.domain.model.TopicStatus;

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
        String timezone,
        List<DayOfWeek> availableDaysOfWeek,
        int slotsPerDay,
        int activeSlotsCount,
        int projectionHorizonDays,
        List<SlotWindowDto> slotWindows,
        List<CycleSlotResponse> cycleSlots,
        List<CalendarExceptionDto> calendarExceptions
) {
    public record CycleSlotResponse(
            int slotOrder,
            UUID topicId,
            String subject,
            String title,
            ParetoBlock block,
            TopicPriority priority,
            TopicStatus status,
            boolean eligibleForProjection
    ) {
        public static CycleSlotResponse from(CycleSlotDetailView view) {
            return new CycleSlotResponse(
                    view.slotOrder(),
                    view.topic().id(),
                    view.topic().subject(),
                    view.topic().title(),
                    view.topic().block(),
                    view.topic().priority(),
                    view.topic().status(),
                    view.eligibleForProjection()
            );
        }
    }

    public static CyclicScheduleDetailResponse from(ScheduleDetailView view) {
        CyclicSchedule s = view.schedule();
        List<DayOfWeek> sortedDays = s.availableDaysOfWeek().stream()
                .sorted(Comparator.comparingInt(DayOfWeek::getValue))
                .toList();
        List<SlotWindowDto> windows = s.slotWindows().stream()
                .sorted(Comparator.comparingInt(w -> w.slotIndex()))
                .map(SlotWindowDto::from)
                .toList();
        List<CycleSlotResponse> slots = view.cycleSlots().stream()
                .map(CycleSlotResponse::from)
                .toList();
        List<CalendarExceptionDto> exceptions = s.calendarExceptions().stream()
                .sorted(Comparator.comparing(e -> e.exceptionDate()))
                .map(CalendarExceptionDto::from)
                .toList();

        return new CyclicScheduleDetailResponse(
                s.id(),
                s.planId(),
                view.planTitle(),
                s.name(),
                s.status(),
                s.startDate(),
                s.timezone().getId(),
                sortedDays,
                s.slotsPerDay(),
                view.activeSlotsCount(),
                s.projectionHorizonDays(),
                windows,
                slots,
                exceptions
        );
    }
}

