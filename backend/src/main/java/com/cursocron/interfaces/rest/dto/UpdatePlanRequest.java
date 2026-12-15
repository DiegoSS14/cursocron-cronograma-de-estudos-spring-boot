package com.cursocron.interfaces.rest.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdatePlanRequest(
        @NotBlank(message = "Título do plano é obrigatório.")
        @Size(max = 160, message = "Título do plano deve ter no máximo 160 caracteres.")
        String title,

        @NotBlank(message = "Concurso ou banca alvo é obrigatório.")
        @Size(max = 160, message = "Concurso ou banca alvo deve ter no máximo 160 caracteres.")
        String targetExam
) {}

