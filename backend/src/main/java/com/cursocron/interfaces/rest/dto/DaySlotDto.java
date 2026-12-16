package com.cursocron.interfaces.rest.dto;

import com.cursocron.application.usecase.CyclicScheduleManagementService.DaySlotInput;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

public record DaySlotDto(
        @NotBlank(message = "Hora de início é obrigatória.")
        @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "startTime deve estar no formato HH:mm.")
        String startTime,

        @NotBlank(message = "Hora de fim é obrigatória.")
        @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "endTime deve estar no formato HH:mm.")
        String endTime,

        Boolean crossesMidnight,

        @NotNull(message = "topicId do slot é obrigatório.")
        UUID topicId
) {
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    public DaySlotInput toInput() {
        return new DaySlotInput(
                LocalTime.parse(startTime, HH_MM),
                LocalTime.parse(endTime, HH_MM),
                Boolean.TRUE.equals(crossesMidnight),
                topicId
        );
    }
}

