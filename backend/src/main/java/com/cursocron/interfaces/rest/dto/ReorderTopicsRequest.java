package com.cursocron.interfaces.rest.dto;

import com.cursocron.domain.model.ParetoBlock;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

public record ReorderTopicsRequest(
        @NotNull(message = "Bloco Pareto é obrigatório.")
        ParetoBlock block,

        @NotEmpty(message = "Informe ao menos um tópico para reordenar.")
        List<@NotNull(message = "ID de tópico inválido.") UUID> orderedTopicIds
) {}

