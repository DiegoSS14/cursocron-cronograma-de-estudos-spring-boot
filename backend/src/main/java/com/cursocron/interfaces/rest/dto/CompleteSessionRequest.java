package com.cursocron.interfaces.rest.dto;

import com.cursocron.domain.model.TopicStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;

public record CompleteSessionRequest(
        @NotNull(message = "Data/hora efetiva de início é obrigatória.")
        OffsetDateTime actualStartAt,

        @NotNull(message = "Data/hora efetiva de fim é obrigatória.")
        OffsetDateTime actualEndAt,

        @NotNull(message = "Quantidade de questões realizadas é obrigatória.")
        @Min(value = 0, message = "Questões realizadas deve ser maior ou igual a zero.")
        Integer questionsDone,

        @NotNull(message = "Quantidade de acertos é obrigatória.")
        @Min(value = 0, message = "Quantidade de acertos deve ser maior ou igual a zero.")
        Integer questionsCorrect,

        @NotNull(message = "Status resultante do tópico é obrigatório.")
        TopicStatus resultingTopicStatus
) {}

