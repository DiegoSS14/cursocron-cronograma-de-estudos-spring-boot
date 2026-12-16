package com.cursocron.interfaces.rest.dto;

import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;
import java.util.UUID;

public record CreateSessionRequest(
        @NotNull UUID scheduleId,
        @NotNull UUID topicId,
        @NotNull OffsetDateTime plannedStartAt,
        @NotNull OffsetDateTime plannedEndAt
) {}
