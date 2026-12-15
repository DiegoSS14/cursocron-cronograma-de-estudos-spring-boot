package com.cursocron.domain.schedule;

import com.cursocron.domain.exception.HistoricalDataProtectedException;
import com.cursocron.domain.model.CyclicSchedule;
import com.cursocron.domain.model.CyclicSchedule.CycleSlot;
import com.cursocron.domain.model.ExecutionOutcome;
import com.cursocron.domain.model.ExecutionSource;
import com.cursocron.domain.model.ParetoBlock;
import com.cursocron.domain.model.RescheduleStrategy;
import com.cursocron.domain.model.ScheduleSlotWindow;
import com.cursocron.domain.model.ScheduleStatus;
import com.cursocron.domain.model.ScheduledSession;
import com.cursocron.domain.model.SessionStatus;
import com.cursocron.domain.model.StudyExecutionLog;
import com.cursocron.domain.model.StudyTopic;
import com.cursocron.domain.model.TopicPriority;
import com.cursocron.domain.model.TopicStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KeepAsIsStrategyTest {

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-15T22:00:00Z");
    private static final OffsetDateTime FIXED_NOW = OffsetDateTime.ofInstant(FIXED_INSTANT, ZoneOffset.UTC);

    private CyclicScheduleEngine engine;
    private UUID planId;
    private UUID scheduleId;
    private StudyTopic topicA;
    private StudyTopic topicB;

    @BeforeEach
    void setUp() {
        engine = new DefaultCyclicScheduleEngine(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        planId = UUID.randomUUID();
        scheduleId = UUID.randomUUID();
        topicA = new StudyTopic(
                UUID.randomUUID(),
                planId,
                ParetoBlock.PRINCIPAL,
                "Direito Constitucional",
                "Controle de Constitucionalidade",
                TopicPriority.ALTA,
                0,
                "30 questões CESPE + jurisprudência",
                120,
                TopicStatus.EM_ANDAMENTO,
                false,
                FIXED_NOW,
                FIXED_NOW
        );
        topicB = new StudyTopic(
                UUID.randomUUID(),
                planId,
                ParetoBlock.PRINCIPAL,
                "Português",
                "Concordância Verbal",
                TopicPriority.MEDIA,
                1,
                "20 questões comentadas",
                80,
                TopicStatus.NAO_INICIADO,
                false,
                FIXED_NOW,
                FIXED_NOW
        );
    }

    @Test
    @DisplayName("KEEP_AS_IS: Deve encerrar sessão como NAO_CONCLUIDO, gerar log imutável com 0 questões e manter projeção futura 100% intacta")
    void shouldCloseTargetAsMissedLogZeroQuestionsAndLeaveFutureSessionsUntouched() {
        LocalDate mon = LocalDate.of(2026, 12, 14);
        LocalDate tue = LocalDate.of(2026, 12, 15);
        LocalDate wed = LocalDate.of(2026, 12, 16);

        CyclicSchedule schedule = new CyclicSchedule(
                scheduleId,
                planId,
                "Turno Noite",
                ScheduleStatus.ATIVO,
                mon,
                SAO_PAULO,
                CyclicSchedule.toBitmask(Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY)),
                1,
                28,
                List.of(
                        new CycleSlot(UUID.randomUUID(), topicA.id(), 0),
                        new CycleSlot(UUID.randomUUID(), topicB.id(), 1)
                ),
                List.of(new ScheduleSlotWindow(UUID.randomUUID(), 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false)),
                List.of(),
                FIXED_NOW,
                FIXED_NOW
        );

        ScheduledSession pastCompleted = session(topicB.id(), mon, 1, 1, SessionStatus.CONCLUIDO);
        ScheduledSession targetTue = session(topicA.id(), tue, 2, 0, SessionStatus.PENDENTE);
        ScheduledSession futureWed = session(topicB.id(), wed, 2, 1, SessionStatus.PENDENTE);

        RescheduleOutcome outcome = engine.applyMissedSessionStrategy(
                schedule,
                List.of(topicA, topicB),
                List.of(pastCompleted, targetTue, futureWed),
                targetTue.id(),
                RescheduleStrategy.KEEP_AS_IS,
                tue,
                FIXED_NOW
        );

        // 1. Target closed as NAO_CONCLUIDO
        assertThat(outcome.closedSession().id()).isEqualTo(targetTue.id());
        assertThat(outcome.closedSession().status()).isEqualTo(SessionStatus.NAO_CONCLUIDO);
        assertThat(outcome.closedSession().updatedAt()).isEqualTo(FIXED_NOW);

        // 2. Immutable execution log obeys all constraints of study_execution_logs
        StudyExecutionLog log = outcome.immutableLogEntry();
        assertThat(log.planId()).isEqualTo(planId);
        assertThat(log.scheduleId()).isEqualTo(scheduleId);
        assertThat(log.scheduledSessionId()).isEqualTo(targetTue.id());
        assertThat(log.topicId()).isEqualTo(topicA.id());
        assertThat(log.topicSubjectSnapshot()).isEqualTo(topicA.subject());
        assertThat(log.topicTitleSnapshot()).isEqualTo(topicA.title());
        assertThat(log.topicBlockSnapshot()).isEqualTo(topicA.block());
        assertThat(log.scheduleNameSnapshot()).isEqualTo(schedule.name());
        assertThat(log.executionSource()).isEqualTo(ExecutionSource.SCHEDULED_SESSION);
        assertThat(log.plannedStartAt()).isEqualTo(targetTue.plannedStartAt());
        assertThat(log.plannedEndAt()).isEqualTo(targetTue.plannedEndAt());
        assertThat(log.actualStartAt()).isNull();
        assertThat(log.actualEndAt()).isNull();
        assertThat(log.recordedAt()).isEqualTo(FIXED_NOW);
        assertThat(log.outcome()).isEqualTo(ExecutionOutcome.NAO_CONCLUIDO);
        assertThat(log.questionsDone()).isEqualTo(0);
        assertThat(log.questionsCorrect()).isEqualTo(0);
        assertThat(log.rescheduleStrategy()).isEqualTo(RescheduleStrategy.KEEP_AS_IS);
        assertThat(log.resultingTopicStatus()).isEqualTo(topicA.status());

        // 3. Zero changes to future sessions
        assertThat(outcome.sessionsToRemove()).isEmpty();
        assertThat(outcome.sessionsToCreateOrUpdate()).isEmpty();
    }

    @Test
    @DisplayName("KEEP_AS_IS: Deve rejeitar operação sobre sessão já encerrada (CONCLUIDO)")
    void shouldRejectAlreadyCompletedSession() {
        LocalDate tue = LocalDate.of(2026, 12, 15);
        CyclicSchedule schedule = new CyclicSchedule(
                scheduleId,
                planId,
                "Turno Noite",
                ScheduleStatus.ATIVO,
                tue,
                SAO_PAULO,
                CyclicSchedule.toBitmask(Set.of(DayOfWeek.TUESDAY)),
                1,
                28,
                List.of(new CycleSlot(UUID.randomUUID(), topicA.id(), 0)),
                List.of(new ScheduleSlotWindow(UUID.randomUUID(), 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false)),
                List.of(),
                FIXED_NOW,
                FIXED_NOW
        );

        ScheduledSession completed = session(topicA.id(), tue, 1, 0, SessionStatus.CONCLUIDO);

        assertThatThrownBy(() -> engine.applyMissedSessionStrategy(
                schedule,
                List.of(topicA),
                List.of(completed),
                completed.id(),
                RescheduleStrategy.KEEP_AS_IS,
                tue,
                FIXED_NOW
        )).isInstanceOf(HistoricalDataProtectedException.class);
    }

    private ScheduledSession session(
            UUID topicId,
            LocalDate date,
            int cycleRound,
            int cyclePosition,
            SessionStatus status
    ) {
        OffsetDateTime start = ZonedDateTime.of(date, LocalTime.of(19, 0), SAO_PAULO).toOffsetDateTime();
        OffsetDateTime end = start.plusHours(1);
        return new ScheduledSession(
                UUID.randomUUID(),
                planId,
                scheduleId,
                topicId,
                date,
                0,
                start,
                end,
                cycleRound,
                cyclePosition,
                false,
                null,
                status,
                FIXED_NOW,
                FIXED_NOW
        );
    }
}
