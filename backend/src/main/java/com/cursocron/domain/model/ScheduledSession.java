package com.cursocron.domain.model;

import com.cursocron.domain.exception.DomainValidationException;
import com.cursocron.domain.exception.HistoricalDataProtectedException;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

public record ScheduledSession(
        UUID id,
        UUID planId,
        UUID scheduleId,
        UUID topicId,
        LocalDate scheduledDate,
        int slotIndex,
        OffsetDateTime plannedStartAt,
        OffsetDateTime plannedEndAt,
        int cycleRound,
        int cyclePosition,
        boolean isReabsorbed,
        Integer reabsorbedOrder,
        SessionStatus status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {

    public ScheduledSession {
        if (id == null) {
            throw new DomainValidationException("id", "Identificador da sessão é obrigatório.");
        }
        if (planId == null) {
            throw new DomainValidationException("planId", "Plano da sessão é obrigatório.");
        }
        if (scheduleId == null) {
            throw new DomainValidationException("scheduleId", "Cronograma da sessão é obrigatório.");
        }
        if (topicId == null) {
            throw new DomainValidationException("topicId", "Tópico da sessão é obrigatório.");
        }
        if (scheduledDate == null) {
            throw new DomainValidationException("scheduledDate", "Data agendada é obrigatória.");
        }
        if (slotIndex < 0) {
            throw new DomainValidationException("slotIndex", "Índice do slot deve ser maior ou igual a zero.");
        }
        if (plannedStartAt == null) {
            throw new DomainValidationException("plannedStartAt", "Data/hora de início prevista é obrigatória.");
        }
        if (plannedEndAt == null) {
            throw new DomainValidationException("plannedEndAt", "Data/hora de fim prevista é obrigatória.");
        }
        if (!plannedEndAt.isAfter(plannedStartAt)) {
            throw new DomainValidationException(
                    "plannedEndAt",
                    "Data/hora de fim prevista deve ser posterior ao início previsto."
            );
        }
        if (cycleRound < 1) {
            throw new DomainValidationException("cycleRound", "Volta do ciclo deve ser maior ou igual a 1.");
        }
        if (cyclePosition < 0) {
            throw new DomainValidationException("cyclePosition", "Posição no ciclo deve ser maior ou igual a zero.");
        }
        if (status == null) {
            throw new DomainValidationException("status", "Status da sessão é obrigatório.");
        }
        if (createdAt == null) {
            throw new DomainValidationException("createdAt", "Data de criação é obrigatória.");
        }
        if (updatedAt == null) {
            throw new DomainValidationException("updatedAt", "Data de atualização é obrigatória.");
        }
    }

    public boolean isTerminal() {
        return status != SessionStatus.PENDENTE;
    }

    public ScheduledSession withPeriod(
            LocalDate newScheduledDate,
            OffsetDateTime newPlannedStartAt,
            OffsetDateTime newPlannedEndAt,
            OffsetDateTime now
    ) {
        Objects.requireNonNull(now, "now must not be null");
        if (isTerminal()) {
            throw new HistoricalDataProtectedException(
                    "Sessões já encerradas (CONCLUIDO ou NAO_CONCLUIDO) são imutáveis e não podem ter período editado."
            );
        }
        return new ScheduledSession(
                this.id,
                this.planId,
                this.scheduleId,
                this.topicId,
                newScheduledDate,
                this.slotIndex,
                newPlannedStartAt,
                newPlannedEndAt,
                this.cycleRound,
                this.cyclePosition,
                this.isReabsorbed,
                this.reabsorbedOrder,
                this.status,
                this.createdAt,
                now
        );
    }

    public ScheduledSession markCompleted(OffsetDateTime now) {
        Objects.requireNonNull(now, "now must not be null");
        if (isTerminal()) {
            throw new HistoricalDataProtectedException(
                    "Sessão já encerrada não pode ser concluída novamente."
            );
        }
        return new ScheduledSession(
                this.id,
                this.planId,
                this.scheduleId,
                this.topicId,
                this.scheduledDate,
                this.slotIndex,
                this.plannedStartAt,
                this.plannedEndAt,
                this.cycleRound,
                this.cyclePosition,
                this.isReabsorbed,
                this.reabsorbedOrder,
                SessionStatus.CONCLUIDO,
                this.createdAt,
                now
        );
    }

    public ScheduledSession markMissed(OffsetDateTime now) {
        Objects.requireNonNull(now, "now must not be null");
        if (isTerminal()) {
            throw new HistoricalDataProtectedException(
                    "Sessão já encerrada não pode ser marcada como não concluída novamente."
            );
        }
        return new ScheduledSession(
                this.id,
                this.planId,
                this.scheduleId,
                this.topicId,
                this.scheduledDate,
                this.slotIndex,
                this.plannedStartAt,
                this.plannedEndAt,
                this.cycleRound,
                this.cyclePosition,
                this.isReabsorbed,
                this.reabsorbedOrder,
                SessionStatus.NAO_CONCLUIDO,
                this.createdAt,
                now
        );
    }

    public ScheduledSession reopen(OffsetDateTime now) {
        Objects.requireNonNull(now, "now must not be null");
        if (!isTerminal()) {
            throw new DomainValidationException(
                    "status",
                    "Apenas sessões encerradas (CONCLUIDO ou NAO_CONCLUIDO) podem ser reabertas."
            );
        }
        return new ScheduledSession(
                this.id,
                this.planId,
                this.scheduleId,
                this.topicId,
                this.scheduledDate,
                this.slotIndex,
                this.plannedStartAt,
                this.plannedEndAt,
                this.cycleRound,
                this.cyclePosition,
                this.isReabsorbed,
                this.reabsorbedOrder,
                SessionStatus.PENDENTE,
                this.createdAt,
                now
        );
    }
}

