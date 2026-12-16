package com.cursocron.domain.schedule;

import com.cursocron.domain.model.CyclicSchedule;
import com.cursocron.domain.model.RescheduleStrategy;
import com.cursocron.domain.model.ScheduledSession;
import com.cursocron.domain.model.StudyTopic;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface CyclicScheduleEngine {

    /**
     * Projeta sessões PENDENTE futuras a partir da configuração do cronograma,
     * preservando todas as sessões já encerradas (CONCLUIDO | NAO_CONCLUIDO)
     * e excluindo tópicos DOMINADO ou arquivados (FR-008, FR-009).
     */
    List<ScheduledSession> projectFutureSessions(
            CyclicSchedule schedule,
            List<StudyTopic> planTopics,
            List<ScheduledSession> existingSessions,
            LocalDate anchorDate,
            LocalDate horizonEndDate
    );

    /**
     * Aplica exatamente uma das 3 estratégias determinísticas (PUSH_QUEUE,
     * REABSORB_CIRCULAR ou KEEP_AS_IS) sobre uma sessão PENDENTE individual,
     * sem modificar nenhum registro passado e sem afetar outros cronogramas.
     */
    default RescheduleOutcome applyMissedSessionStrategy(
            CyclicSchedule schedule,
            List<StudyTopic> planTopics,
            List<ScheduledSession> scheduleSessions,
            UUID targetSessionId,
            RescheduleStrategy strategy,
            LocalDate referenceDate,
            OffsetDateTime now
    ) {
        return applyMissedSessionStrategy(
                schedule,
                planTopics,
                scheduleSessions,
                targetSessionId,
                strategy,
                referenceDate,
                now,
                null,
                null
        );
    }

    RescheduleOutcome applyMissedSessionStrategy(
            CyclicSchedule schedule,
            List<StudyTopic> planTopics,
            List<ScheduledSession> scheduleSessions,
            UUID targetSessionId,
            RescheduleStrategy strategy,
            LocalDate referenceDate,
            OffsetDateTime now,
            OffsetDateTime customPlannedStartAt,
            OffsetDateTime customPlannedEndAt
    );

    /**
     * Detecta sobreposições de intervalo [plannedStartAt, plannedEndAt) entre
     * sessões ativas (no mesmo cronograma ou entre múltiplos cronogramas)
     * sem excluir nem sobrescrever eventos (FR-007).
     */
    Map<UUID, List<UUID>> detectTimeConflicts(List<ScheduledSession> sessions);
}

