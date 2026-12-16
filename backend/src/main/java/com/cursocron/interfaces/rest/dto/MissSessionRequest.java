package com.cursocron.interfaces.rest.dto;

import com.cursocron.domain.model.RescheduleStrategy;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.OffsetDateTime;

public record MissSessionRequest(
        @NotNull(message = "Estratégia de reagendamento é obrigatória.")
        RescheduleStrategy strategy,
        LocalDate referenceDate,
        OffsetDateTime plannedStartAt,
        OffsetDateTime plannedEndAt
) {}
