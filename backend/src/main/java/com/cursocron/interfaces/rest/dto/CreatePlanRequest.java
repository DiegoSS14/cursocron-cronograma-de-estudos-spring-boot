package com.cursocron.interfaces.rest.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreatePlanRequest(
        @NotBlank(message = "Título do plano é obrigatório.")
        @Size(max = 160, message = "Título do plano deve ter no máximo 160 caracteres.")
        String title,

        @NotBlank(message = "Concurso ou banca alvo é obrigatório.")
        @Size(max = 160, message = "Concurso ou banca alvo deve ter no máximo 160 caracteres.")
        String targetExam,

        @Valid
        List<CreateTopicRequest> topics
) {}

