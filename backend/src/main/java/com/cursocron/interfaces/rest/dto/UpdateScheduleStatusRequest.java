package com.cursocron.interfaces.rest.dto;

import com.cursocron.domain.model.ScheduleStatus;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record UpdateScheduleStatusRequest(
        @NotNull(message = "Status do cronograma é obrigatório.")
        ScheduleStatus status,

        LocalDate referenceDate
) {}

