package com.cursocron.domain.model;

import com.cursocron.domain.exception.DomainValidationException;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

public record StudyTopic(
        UUID id,
        UUID planId,
        ParetoBlock block,
        String subject,
        String title,
        TopicPriority priority,
        int displayOrder,
        String recommendedAction,
        int questionGoal,
        TopicStatus status,
        boolean archived,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {

    public StudyTopic {
        if (id == null) {
            throw new DomainValidationException("id", "Identificador do tópico é obrigatório.");
        }
        if (planId == null) {
            throw new DomainValidationException("planId", "Plano do tópico é obrigatório.");
        }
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
        if (status == null) {
            throw new DomainValidationException("status", "Status do tópico é obrigatório.");
        }
        if (createdAt == null) {
            throw new DomainValidationException("createdAt", "Data de criação é obrigatória.");
        }
        if (updatedAt == null) {
            throw new DomainValidationException("updatedAt", "Data de atualização é obrigatória.");
        }
    }

    public static StudyTopic create(
            UUID planId,
            ParetoBlock block,
            String subject,
            String title,
            TopicPriority priority,
            int displayOrder,
            String recommendedAction,
            int questionGoal,
            OffsetDateTime now
    ) {
        Objects.requireNonNull(now, "now must not be null");
        return new StudyTopic(
                UUID.randomUUID(),
                planId,
                block,
                subject,
                title,
                priority,
                displayOrder,
                recommendedAction,
                questionGoal,
                TopicStatus.NAO_INICIADO,
                false,
                now,
                now
        );
    }

    public boolean isEligibleForCycleProjection() {
        return !archived && status != TopicStatus.DOMINADO;
    }

    public StudyTopic withUpdatedDetails(
            ParetoBlock newBlock,
            String newSubject,
            String newTitle,
            TopicPriority newPriority,
            int newDisplayOrder,
            String newRecommendedAction,
            int newQuestionGoal,
            TopicStatus newStatus,
            OffsetDateTime now
    ) {
        Objects.requireNonNull(now, "now must not be null");
        return new StudyTopic(
                this.id,
                this.planId,
                newBlock,
                newSubject,
                newTitle,
                newPriority,
                newDisplayOrder,
                newRecommendedAction,
                newQuestionGoal,
                newStatus,
                this.archived,
                this.createdAt,
                now
        );
    }

    public StudyTopic withDisplayOrder(int newDisplayOrder, OffsetDateTime now) {
        Objects.requireNonNull(now, "now must not be null");
        return new StudyTopic(
                this.id,
                this.planId,
                this.block,
                this.subject,
                this.title,
                this.priority,
                newDisplayOrder,
                this.recommendedAction,
                this.questionGoal,
                this.status,
                this.archived,
                this.createdAt,
                now
        );
    }

    public StudyTopic withArchived(boolean newArchived, OffsetDateTime now) {
        Objects.requireNonNull(now, "now must not be null");
        return new StudyTopic(
                this.id,
                this.planId,
                this.block,
                this.subject,
                this.title,
                this.priority,
                this.displayOrder,
                this.recommendedAction,
                this.questionGoal,
                this.status,
                newArchived,
                this.createdAt,
                now
        );
    }

    public StudyTopic withStatus(TopicStatus newStatus, OffsetDateTime now) {
        Objects.requireNonNull(now, "now must not be null");
        return new StudyTopic(
                this.id,
                this.planId,
                this.block,
                this.subject,
                this.title,
                this.priority,
                this.displayOrder,
                this.recommendedAction,
                this.questionGoal,
                newStatus,
                this.archived,
                this.createdAt,
                now
        );
    }
}

