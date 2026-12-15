package com.cursocron.interfaces.rest.dto;

import com.cursocron.domain.model.ParetoBlock;
import com.cursocron.domain.model.TopicPriority;
import com.cursocron.domain.model.TopicStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateTopicRequest(
        @NotNull(message = "Bloco Pareto é obrigatório.")
        ParetoBlock block,

        @NotBlank(message = "Matéria é obrigatória.")
        @Size(max = 120, message = "Matéria deve ter no máximo 120 caracteres.")
        String subject,

        @NotBlank(message = "Assunto/tópico é obrigatório.")
        @Size(max = 240, message = "Assunto/tópico deve ter no máximo 240 caracteres.")
        String title,

        @NotNull(message = "Prioridade é obrigatória.")
        TopicPriority priority,

        @NotNull(message = "Ordem de exibição é obrigatória.")
        @Min(value = 0, message = "Ordem de exibição deve ser maior ou igual a zero.")
        Integer displayOrder,

        @NotBlank(message = "Ação recomendada é obrigatória.")
        String recommendedAction,

        @NotNull(message = "Meta de questões é obrigatória.")
        @Min(value = 0, message = "Meta de questões deve ser maior ou igual a zero.")
        Integer questionGoal,

        @NotNull(message = "Status do tópico é obrigatório.")
        TopicStatus status
) {}

