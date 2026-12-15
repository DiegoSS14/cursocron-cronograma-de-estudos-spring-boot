package com.cursocron.interfaces.rest.dto;

import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;

public record UpdateSessionPeriodRequest(
        @NotNull(message = "plannedStartAt é obrigatório.")
        OffsetDateTime plannedStartAt,

        @NotNull(message = "plannedEndAt é obrigatório.")
        OffsetDateTime plannedEndAt
) {}

