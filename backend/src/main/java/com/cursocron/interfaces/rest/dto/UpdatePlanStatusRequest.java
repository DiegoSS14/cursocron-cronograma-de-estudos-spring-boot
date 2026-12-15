package com.cursocron.interfaces.rest.dto;

import com.cursocron.domain.model.PlanStatus;
import jakarta.validation.constraints.NotNull;

public record UpdatePlanStatusRequest(
        @NotNull(message = "Status do plano é obrigatório.")
        PlanStatus status
) {}

