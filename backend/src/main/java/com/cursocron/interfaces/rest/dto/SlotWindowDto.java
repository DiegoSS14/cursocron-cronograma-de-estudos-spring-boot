package com.cursocron.interfaces.rest.dto;

import com.cursocron.application.usecase.CyclicScheduleManagementService.SlotWindowInput;
import com.cursocron.domain.model.ScheduleSlotWindow;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public record SlotWindowDto(
        @NotNull(message = "slotIndex é obrigatório.")
        @Min(value = 0, message = "slotIndex deve ser maior ou igual a zero.")
        Integer slotIndex,

        @NotBlank(message = "Hora de início é obrigatória.")
        @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "startTime deve estar no formato HH:mm.")
        String startTime,

        @NotBlank(message = "Hora de fim é obrigatória.")
        @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "endTime deve estar no formato HH:mm.")
        String endTime,

        Boolean crossesMidnight
) {
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    public SlotWindowInput toInput() {
        return new SlotWindowInput(
                slotIndex,
                LocalTime.parse(startTime, HH_MM),
                LocalTime.parse(endTime, HH_MM),
                Boolean.TRUE.equals(crossesMidnight)
        );
    }

    public static SlotWindowDto from(ScheduleSlotWindow window) {
        return new SlotWindowDto(
                window.slotIndex(),
                window.startTime().format(HH_MM),
                window.endTime().format(HH_MM),
                window.crossesMidnight()
        );
    }
}

