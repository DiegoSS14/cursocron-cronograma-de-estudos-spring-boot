package com.cursocron.interfaces.rest.dto;

import com.cursocron.application.usecase.CyclicScheduleManagementService.WeekDaySlotsInput;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.DayOfWeek;
import java.util.List;

public record WeekDaySlotsDto(
        @NotNull(message = "dayOfWeek é obrigatório.")
        DayOfWeek dayOfWeek,

        @NotNull(message = "Lista de slots do dia é obrigatória.")
        List<@NotNull(message = "Slot não pode ser nulo.") @Valid DaySlotDto> slots
) {
    public WeekDaySlotsInput toInput() {
        return new WeekDaySlotsInput(
                dayOfWeek,
                slots.stream().map(DaySlotDto::toInput).toList()
        );
    }
}

