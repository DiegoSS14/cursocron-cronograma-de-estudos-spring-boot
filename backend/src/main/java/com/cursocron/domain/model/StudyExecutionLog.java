package com.cursocron.domain.model;

import com.cursocron.domain.exception.DomainValidationException;

import java.time.OffsetDateTime;
import java.util.UUID;

public record StudyExecutionLog(
        UUID id,
        UUID planId,
        UUID scheduleId,
        UUID scheduledSessionId,
        UUID topicId,
        String topicSubjectSnapshot,
        String topicTitleSnapshot,
        ParetoBlock topicBlockSnapshot,
        String scheduleNameSnapshot,
        ExecutionSource executionSource,
        OffsetDateTime plannedStartAt,
        OffsetDateTime plannedEndAt,
        OffsetDateTime actualStartAt,
        OffsetDateTime actualEndAt,
        OffsetDateTime recordedAt,
        ExecutionOutcome outcome,
        int questionsDone,
        int questionsCorrect,
        RescheduleStrategy rescheduleStrategy,
        TopicStatus resultingTopicStatus
) {

    public StudyExecutionLog {
        if (id == null) {
            throw new DomainValidationException("id", "Identificador do registro de execução é obrigatório.");
        }
        if (planId == null) {
            throw new DomainValidationException("planId", "Plano do registro de execução é obrigatório.");
        }
        if (topicId == null) {
            throw new DomainValidationException("topicId", "Tópico do registro de execução é obrigatório.");
        }
        if (topicSubjectSnapshot == null || topicSubjectSnapshot.trim().isEmpty()) {
            throw new DomainValidationException("topicSubjectSnapshot", "Snapshot da matéria é obrigatório.");
        }
        topicSubjectSnapshot = topicSubjectSnapshot.trim();
        if (topicTitleSnapshot == null || topicTitleSnapshot.trim().isEmpty()) {
            throw new DomainValidationException("topicTitleSnapshot", "Snapshot do título do tópico é obrigatório.");
        }
        topicTitleSnapshot = topicTitleSnapshot.trim();
        if (topicBlockSnapshot == null) {
            throw new DomainValidationException("topicBlockSnapshot", "Snapshot do bloco Pareto é obrigatório.");
        }
        if (executionSource == null) {
            throw new DomainValidationException("executionSource", "Origem da execução é obrigatória.");
        }
        if (recordedAt == null) {
            throw new DomainValidationException("recordedAt", "Timestamp de registro (recordedAt) é obrigatório.");
        }
        if (outcome == null) {
            throw new DomainValidationException("outcome", "Desfecho da execução é obrigatório.");
        }
        if (resultingTopicStatus == null) {
            throw new DomainValidationException("resultingTopicStatus", "Status resultante do tópico é obrigatório.");
        }
        if (questionsDone < 0) {
            throw new DomainValidationException("questionsDone", "Questões realizadas deve ser maior ou igual a zero.");
        }
        if (questionsCorrect < 0) {
            throw new DomainValidationException("questionsCorrect", "Acertos deve ser maior ou igual a zero.");
        }
        if (questionsCorrect > questionsDone) {
            throw new DomainValidationException(
                    "questionsCorrect",
                    "Quantidade de acertos não pode exceder questões realizadas."
            );
        }

        if (outcome == ExecutionOutcome.CONCLUIDO) {
            if (rescheduleStrategy != null) {
                throw new DomainValidationException(
                        "rescheduleStrategy",
                        "Estratégia de reagendamento deve ser nula para execuções concluídas."
                );
            }
            if (actualStartAt == null || actualEndAt == null || !actualEndAt.isAfter(actualStartAt)) {
                throw new DomainValidationException(
                        "actualEndAt",
                        "Data/hora efetiva de fim deve ser posterior à data/hora efetiva de início."
                );
            }
        } else {
            if (rescheduleStrategy == null) {
                throw new DomainValidationException(
                        "rescheduleStrategy",
                        "Estratégia de reagendamento é obrigatória para execuções não concluídas."
                );
            }
            if (questionsDone != 0 || questionsCorrect != 0) {
                throw new DomainValidationException(
                        "questionsDone",
                        "Execuções não concluídas devem registrar 0 questões realizadas e 0 acertos."
                );
            }
        }

        if (executionSource == ExecutionSource.SCHEDULED_SESSION) {
            if (scheduleId == null || scheduledSessionId == null || plannedStartAt == null || plannedEndAt == null) {
                throw new DomainValidationException(
                        "scheduledSessionId",
                        "Execuções de sessão agendada exigem scheduleId, scheduledSessionId e período planejado."
                );
            }
        } else {
            if (outcome != ExecutionOutcome.CONCLUIDO || scheduledSessionId != null) {
                throw new DomainValidationException(
                        "executionSource",
                        "Estudo pontual deve ter outcome CONCLUIDO e scheduledSessionId nulo."
                );
            }
        }
    }
}

