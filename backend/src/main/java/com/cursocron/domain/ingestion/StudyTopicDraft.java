package com.cursocron.domain.ingestion;

import com.cursocron.domain.exception.DomainValidationException;
import com.cursocron.domain.model.ParetoBlock;
import com.cursocron.domain.model.TopicPriority;

public record StudyTopicDraft(
        ParetoBlock block,
        String subject,
        String title,
        TopicPriority priority,
        int displayOrder,
        String recommendedAction,
        int questionGoal
) {

    public StudyTopicDraft {
        if (block == null) {
            throw new DomainValidationException("block", "Bloco Pareto (PRINCIPAL ou BAIXO_RISCO) é obrigatório.");
        }
        if (subject == null || subject.trim().isEmpty()) {
            throw new DomainValidationException("subject", "Matéria é obrigatória.");
        }
        subject = subject.trim();
        if (subject.length() > 120) {
            throw new DomainValidationException("subject", "Matéria deve ter no máximo 120 caracteres.");
        }
        if (title == null || title.trim().isEmpty()) {
            throw new DomainValidationException("title", "Assunto/tópico é obrigatório.");
        }
        title = title.trim();
        if (title.length() > 240) {
            throw new DomainValidationException("title", "Assunto/tópico deve ter no máximo 240 caracteres.");
        }
        if (priority == null) {
            throw new DomainValidationException("priority", "Prioridade é obrigatória.");
        }
        if (displayOrder < 0) {
            throw new DomainValidationException("displayOrder", "Ordem de exibição deve ser maior ou igual a zero.");
        }
        if (recommendedAction == null || recommendedAction.trim().isEmpty()) {
            throw new DomainValidationException("recommendedAction", "Ação recomendada é obrigatória.");
        }
        recommendedAction = recommendedAction.trim();
        if (questionGoal < 0) {
            throw new DomainValidationException("questionGoal", "Meta de questões deve ser maior ou igual a zero.");
        }
    }
}

