package com.cursocron.domain.kpi;

import com.cursocron.domain.exception.DomainValidationException;
import com.cursocron.domain.model.ParetoBlock;

import java.util.UUID;

public record TopicMetricsInput(
        UUID topicId,
        ParetoBlock block,
        int questionGoal,
        boolean archived,
        int questionsDone,
        int questionsCorrect
) {
    public TopicMetricsInput {
        if (topicId == null) {
            throw new DomainValidationException("topicId", "Identificador do tópico é obrigatório para cálculo de KPIs.");
        }
        if (block == null) {
            throw new DomainValidationException("block", "Bloco Pareto do tópico é obrigatório para cálculo de KPIs.");
        }
        if (questionGoal < 0) {
            throw new DomainValidationException("questionGoal", "Meta de questões do tópico não pode ser negativa.");
        }
        if (questionsDone < 0) {
            throw new DomainValidationException("questionsDone", "Questões realizadas não pode ser negativo.");
        }
        if (questionsCorrect < 0) {
            throw new DomainValidationException("questionsCorrect", "Questões corretas não pode ser negativo.");
        }
        if (questionsCorrect > questionsDone) {
            throw new DomainValidationException(
                    "questionsCorrect",
                    "Quantidade de acertos não pode exceder a quantidade de questões realizadas."
            );
        }
    }
}

