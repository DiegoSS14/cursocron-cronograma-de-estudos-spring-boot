package com.cursocron.domain.schedule;

import com.cursocron.domain.exception.HistoricalDataProtectedException;
import com.cursocron.domain.model.CalendarExceptionType;
import com.cursocron.domain.model.CyclicSchedule;
import com.cursocron.domain.model.CyclicSchedule.CycleSlot;
import com.cursocron.domain.model.ExecutionOutcome;
import com.cursocron.domain.model.ExecutionSource;
import com.cursocron.domain.model.ParetoBlock;
import com.cursocron.domain.model.RescheduleStrategy;
import com.cursocron.domain.model.ScheduleCalendarException;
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

class PushQueueStrategyTest {

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-18T12:00:00Z");
    private static final OffsetDateTime FIXED_NOW = OffsetDateTime.ofInstant(FIXED_INSTANT, ZoneOffset.UTC);

    private CyclicScheduleEngine engine;
    private UUID planId;
    private UUID scheduleId;
    private StudyTopic topicA;
    private StudyTopic topicB;
    private StudyTopic topicC;

    @BeforeEach
    void setUp() {
        engine = new DefaultCyclicScheduleEngine(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        planId = UUID.randomUUID();
        scheduleId = UUID.randomUUID();
        topicA = createTopic("Direito Administrativo", "Atos Administrativos", TopicStatus.EM_ANDAMENTO);
        topicB = createTopic("Português", "Interpretação de Textos", TopicStatus.NAO_INICIADO);
        topicC = createTopic("TI", "SQL e Otimização", TopicStatus.NAO_INICIADO);
    }

    @Test
    @DisplayName("PUSH_QUEUE: Deve deslocar +1 dia disponível em cascata saltando finais de semana e exceções BLOCKED")
    void shouldPushQueueInCascadeSkippingWeekendsAndBlockedExceptions() {
        // Mon..Fri available; Mon 2026-12-21 is BLOCKED -> Friday 2026-12-18 must jump over Sat/Sun/Mon to Tue 2026-12-22
        LocalDate fri = LocalDate.of(2026, 12, 18);
        LocalDate blockedMon = LocalDate.of(2026, 12, 21);
        LocalDate tue = LocalDate.of(2026, 12, 22);
        LocalDate wed = LocalDate.of(2026, 12, 23);
        LocalDate thu = LocalDate.of(2026, 12, 24);

        CyclicSchedule schedule = buildSchedule(
                LocalDate.of(2026, 12, 17),
                Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
                List.of(new ScheduleSlotWindow(UUID.randomUUID(), 0, LocalTime.of(19, 0), LocalTime.of(20, 30), false)),
                List.of(
                        new CycleSlot(UUID.randomUUID(), topicA.id(), 0),
                        new CycleSlot(UUID.randomUUID(), topicB.id(), 1),
                        new CycleSlot(UUID.randomUUID(), topicC.id(), 2)
                ),
                List.of(new ScheduleCalendarException(
                        UUID.randomUUID(), blockedMon, CalendarExceptionType.BLOCKED, "Recesso"
                ))
        );

        ScheduledSession pastCompleted = session(scheduleId, topicC.id(), LocalDate.of(2026, 12, 17), 0, 1, 2, SessionStatus.CONCLUIDO);
        ScheduledSession targetFri = session(scheduleId, topicA.id(), fri, 0, 2, 0, SessionStatus.PENDENTE);
        ScheduledSession futureTue = session(scheduleId, topicB.id(), tue, 0, 2, 1, SessionStatus.PENDENTE);
        ScheduledSession futureWed = session(scheduleId, topicC.id(), wed, 0, 2, 2, SessionStatus.PENDENTE);

        // Include a session from ANOTHER schedule to verify strict scheduleId isolation
        UUID otherScheduleId = UUID.randomUUID();
        ScheduledSession otherScheduleSession = session(otherScheduleId, topicB.id(), fri, 0, 1, 0, SessionStatus.PENDENTE);

        RescheduleOutcome outcome = engine.applyMissedSessionStrategy(
                schedule,
                List.of(topicA, topicB, topicC),
                List.of(pastCompleted, targetFri, futureTue, futureWed, otherScheduleSession),
                targetFri.id(),
                RescheduleStrategy.PUSH_QUEUE,
                fri,
                FIXED_NOW
        );

        // 1. Target closed as NAO_CONCLUIDO + valid immutable execution log
        assertThat(outcome.closedSession().id()).isEqualTo(targetFri.id());
        assertThat(outcome.closedSession().status()).isEqualTo(SessionStatus.NAO_CONCLUIDO);

        StudyExecutionLog log = outcome.immutableLogEntry();
        assertThat(log.outcome()).isEqualTo(ExecutionOutcome.NAO_CONCLUIDO);
        assertThat(log.rescheduleStrategy()).isEqualTo(RescheduleStrategy.PUSH_QUEUE);
        assertThat(log.executionSource()).isEqualTo(ExecutionSource.SCHEDULED_SESSION);
        assertThat(log.questionsDone()).isEqualTo(0);
        assertThat(log.questionsCorrect()).isEqualTo(0);
        assertThat(log.actualStartAt()).isNull();
        assertThat(log.actualEndAt()).isNull();
        assertThat(log.plannedStartAt()).isEqualTo(targetFri.plannedStartAt());
        assertThat(log.plannedEndAt()).isEqualTo(targetFri.plannedEndAt());
        assertThat(log.recordedAt()).isEqualTo(FIXED_NOW);
        assertThat(log.topicSubjectSnapshot()).isEqualTo(topicA.subject());
        assertThat(log.topicTitleSnapshot()).isEqualTo(topicA.title());
        assertThat(log.scheduleNameSnapshot()).isEqualTo(schedule.name());
        assertThat(log.resultingTopicStatus()).isEqualTo(topicA.status());

        // 2. Only future PENDENTE sessions of the target schedule are removed (never past CONCLUIDO or other schedules)
        assertThat(outcome.sessionsToRemove())
                .containsExactlyInAnyOrder(futureTue.id(), futureWed.id())
                .doesNotContain(pastCompleted.id(), targetFri.id(), otherScheduleSession.id());

        // 3. Cascade shifted +1 available day: A -> Tue, B -> Wed, C -> Thu (Sat/Sun/BLOCKED Mon skipped!)
        assertThat(outcome.sessionsToCreateOrUpdate()).hasSize(3);
        assertThat(outcome.sessionsToCreateOrUpdate())
                .extracting(ScheduledSession::topicId)
                .containsExactly(topicA.id(), topicB.id(), topicC.id());
        assertThat(outcome.sessionsToCreateOrUpdate())
                .extracting(ScheduledSession::scheduledDate)
                .containsExactly(tue, wed, thu);
        assertThat(outcome.sessionsToCreateOrUpdate())
                .allSatisfy(s -> {
                    assertThat(s.scheduleId()).isEqualTo(scheduleId);
                    assertThat(s.status()).isEqualTo(SessionStatus.PENDENTE);
                    assertThat(s.scheduledDate()).isNotEqualTo(blockedMon);
                });
    }

    @Test
    @DisplayName("PUSH_QUEUE: Deve preservar 100% sessões já encerradas (CONCLUIDO/NAO_CONCLUIDO) no meio da fila")
    void shouldSkipAndPreserveTerminalSessionsDuringCascadePush() {
        LocalDate mon = LocalDate.of(2026, 12, 14);
        LocalDate tue = LocalDate.of(2026, 12, 15);
        LocalDate wed = LocalDate.of(2026, 12, 16);
        LocalDate thu = LocalDate.of(2026, 12, 17);

        CyclicSchedule schedule = buildSchedule(
                mon,
                Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
                List.of(new ScheduleSlotWindow(UUID.randomUUID(), 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false)),
                List.of(
                        new CycleSlot(UUID.randomUUID(), topicA.id(), 0),
                        new CycleSlot(UUID.randomUUID(), topicB.id(), 1),
                        new CycleSlot(UUID.randomUUID(), topicC.id(), 2)
                ),
                List.of()
        );

        ScheduledSession targetMon = session(scheduleId, topicA.id(), mon, 0, 1, 0, SessionStatus.PENDENTE);
        // Tuesday was already completed early -> MUST NOT be removed or overwritten!
        ScheduledSession completedTue = session(scheduleId, topicB.id(), tue, 0, 1, 1, SessionStatus.CONCLUIDO);
        ScheduledSession pendingWed = session(scheduleId, topicC.id(), wed, 0, 1, 2, SessionStatus.PENDENTE);

        RescheduleOutcome outcome = engine.applyMissedSessionStrategy(
                schedule,
                List.of(topicA, topicB, topicC),
                List.of(targetMon, completedTue, pendingWed),
                targetMon.id(),
                RescheduleStrategy.PUSH_QUEUE,
                mon,
                FIXED_NOW
        );

        assertThat(outcome.sessionsToRemove())
                .containsExactly(pendingWed.id())
                .doesNotContain(completedTue.id());

        // Tuesday is occupied by completedTue -> A lands on Wed, C shifts to Thu
        assertThat(outcome.sessionsToCreateOrUpdate())
                .extracting(ScheduledSession::topicId, ScheduledSession::scheduledDate)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(topicA.id(), wed),
                        org.assertj.core.groups.Tuple.tuple(topicC.id(), thu)
                );
    }

    @Test
    @DisplayName("PUSH_QUEUE: Pendência retroativa nunca deve agendar sessão em data anterior a referenceDate")
    void shouldNeverScheduleBeforeReferenceDateForOverdueSession() {
        LocalDate mon = LocalDate.of(2026, 12, 14);
        LocalDate tue = LocalDate.of(2026, 12, 15);
        LocalDate wed = LocalDate.of(2026, 12, 16);
        LocalDate thu = LocalDate.of(2026, 12, 17);
        LocalDate friRef = LocalDate.of(2026, 12, 18); // referenceDate is Friday
        LocalDate nextMon = LocalDate.of(2026, 12, 21);
        LocalDate nextTue = LocalDate.of(2026, 12, 22);

        CyclicSchedule schedule = buildSchedule(
                mon,
                Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
                List.of(new ScheduleSlotWindow(UUID.randomUUID(), 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false)),
                List.of(
                        new CycleSlot(UUID.randomUUID(), topicA.id(), 0),
                        new CycleSlot(UUID.randomUUID(), topicB.id(), 1),
                        new CycleSlot(UUID.randomUUID(), topicC.id(), 2)
                ),
                List.of()
        );

        ScheduledSession overdueMon = session(scheduleId, topicA.id(), mon, 0, 1, 0, SessionStatus.PENDENTE);
        ScheduledSession overdueTue = session(scheduleId, topicB.id(), tue, 0, 1, 1, SessionStatus.PENDENTE);
        ScheduledSession completedWed = session(scheduleId, topicC.id(), wed, 0, 1, 2, SessionStatus.CONCLUIDO);
        ScheduledSession missedThu = session(scheduleId, topicA.id(), thu, 0, 2, 0, SessionStatus.NAO_CONCLUIDO);
        ScheduledSession todayFri = session(scheduleId, topicB.id(), friRef, 0, 2, 1, SessionStatus.PENDENTE);
        ScheduledSession futureMon = session(scheduleId, topicC.id(), nextMon, 0, 2, 2, SessionStatus.PENDENTE);

        RescheduleOutcome outcome = engine.applyMissedSessionStrategy(
                schedule,
                List.of(topicA, topicB, topicC),
                List.of(overdueMon, overdueTue, completedWed, missedThu, todayFri, futureMon),
                overdueMon.id(),
                RescheduleStrategy.PUSH_QUEUE,
                friRef,
                FIXED_NOW
        );

        // Overdue Tuesday (< referenceDate) and terminal sessions remain untouched (FR-019)
        assertThat(outcome.sessionsToRemove())
                .containsExactlyInAnyOrder(todayFri.id(), futureMon.id())
                .doesNotContain(overdueTue.id(), completedWed.id(), missedThu.id());

        // All newly created sessions are on or after referenceDate (Fri -> Mon -> Tue)
        assertThat(outcome.sessionsToCreateOrUpdate())
                .allSatisfy(s -> assertThat(s.scheduledDate()).isAfterOrEqualTo(friRef));
        assertThat(outcome.sessionsToCreateOrUpdate())
                .extracting(ScheduledSession::topicId, ScheduledSession::scheduledDate)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(topicA.id(), friRef),
                        org.assertj.core.groups.Tuple.tuple(topicB.id(), nextMon),
                        org.assertj.core.groups.Tuple.tuple(topicC.id(), nextTue)
                );
    }

    @Test
    @DisplayName("PUSH_QUEUE (SC-004): Execuções repetidas sobre o mesmo estado devem produzir resultado 100% determinístico e bloquear sessão terminal")
    void shouldBeFullyDeterministicAndRejectTerminalSession() {
        LocalDate mon = LocalDate.of(2026, 12, 14);
        LocalDate tue = LocalDate.of(2026, 12, 15);
        LocalDate wed = LocalDate.of(2026, 12, 16);

        CyclicSchedule schedule = buildSchedule(
                mon,
                Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
                List.of(
                        new ScheduleSlotWindow(UUID.randomUUID(), 0, LocalTime.of(8, 0), LocalTime.of(9, 0), false),
                        new ScheduleSlotWindow(UUID.randomUUID(), 1, LocalTime.of(19, 0), LocalTime.of(20, 0), false)
                ),
                List.of(
                        new CycleSlot(UUID.randomUUID(), topicA.id(), 0),
                        new CycleSlot(UUID.randomUUID(), topicB.id(), 1),
                        new CycleSlot(UUID.randomUUID(), topicC.id(), 2)
                ),
                List.of()
        );

        ScheduledSession s1 = session(scheduleId, topicA.id(), mon, 0, 1, 0, SessionStatus.PENDENTE);
        ScheduledSession s2 = session(scheduleId, topicB.id(), mon, 1, 1, 1, SessionStatus.PENDENTE);
        ScheduledSession s3 = session(scheduleId, topicC.id(), tue, 0, 1, 2, SessionStatus.PENDENTE);
        ScheduledSession s4 = session(scheduleId, topicA.id(), tue, 1, 2, 0, SessionStatus.PENDENTE);
        List<ScheduledSession> initial = List.of(s1, s2, s3, s4);

        RescheduleOutcome run1 = engine.applyMissedSessionStrategy(
                schedule, List.of(topicA, topicB, topicC), initial, s1.id(), RescheduleStrategy.PUSH_QUEUE, mon, FIXED_NOW
        );
        RescheduleOutcome run2 = engine.applyMissedSessionStrategy(
                schedule, List.of(topicA, topicB, topicC), initial, s1.id(), RescheduleStrategy.PUSH_QUEUE, mon, FIXED_NOW
        );

        assertThat(run2.sessionsToRemove()).isEqualTo(run1.sessionsToRemove());
        assertThat(run2.sessionsToCreateOrUpdate()).hasSize(run1.sessionsToCreateOrUpdate().size());
        for (int i = 0; i < run1.sessionsToCreateOrUpdate().size(); i++) {
            ScheduledSession a = run1.sessionsToCreateOrUpdate().get(i);
            ScheduledSession b = run2.sessionsToCreateOrUpdate().get(i);
            assertThat(b.topicId()).isEqualTo(a.topicId());
            assertThat(b.scheduledDate()).isEqualTo(a.scheduledDate());
            assertThat(b.slotIndex()).isEqualTo(a.slotIndex());
            assertThat(b.plannedStartAt()).isEqualTo(a.plannedStartAt());
            assertThat(b.plannedEndAt()).isEqualTo(a.plannedEndAt());
            assertThat(b.cycleRound()).isEqualTo(a.cycleRound());
            assertThat(b.cyclePosition()).isEqualTo(a.cyclePosition());
        }
        // Verify multi-slot shift: A -> Mon slot 1, B -> Tue slot 0, C -> Tue slot 1, A -> Wed slot 0
        assertThat(run1.sessionsToCreateOrUpdate())
                .extracting(ScheduledSession::topicId, ScheduledSession::scheduledDate, ScheduledSession::slotIndex)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(topicA.id(), mon, 1),
                        org.assertj.core.groups.Tuple.tuple(topicB.id(), tue, 0),
                        org.assertj.core.groups.Tuple.tuple(topicC.id(), tue, 1),
                        org.assertj.core.groups.Tuple.tuple(topicA.id(), wed, 0)
                );

        // Terminal session must throw HistoricalDataProtectedException
        ScheduledSession alreadyClosed = s1.markMissed(FIXED_NOW);
        assertThatThrownBy(() -> engine.applyMissedSessionStrategy(
                schedule,
                List.of(topicA, topicB, topicC),
                List.of(alreadyClosed, s2),
                alreadyClosed.id(),
                RescheduleStrategy.PUSH_QUEUE,
                mon,
                FIXED_NOW
        )).isInstanceOf(HistoricalDataProtectedException.class);
    }

    private StudyTopic createTopic(String subject, String title, TopicStatus status) {
        return new StudyTopic(
                UUID.randomUUID(),
                planId,
                ParetoBlock.PRINCIPAL,
                subject,
                title,
                TopicPriority.ALTA,
                0,
                "Resolver 30 questões FCC",
                100,
                status,
                false,
                FIXED_NOW,
                FIXED_NOW
        );
    }

    private CyclicSchedule buildSchedule(
            LocalDate startDate,
            Set<DayOfWeek> days,
            List<ScheduleSlotWindow> windows,
            List<CycleSlot> slots,
            List<ScheduleCalendarException> exceptions
    ) {
        return new CyclicSchedule(
                scheduleId,
                planId,
                "Turno Noturno — Núcleo 80/20",
                ScheduleStatus.ATIVO,
                startDate,
                SAO_PAULO,
                CyclicSchedule.toBitmask(days),
                windows.size(),
                28,
                slots,
                windows,
                exceptions,
                FIXED_NOW,
                FIXED_NOW
        );
    }

    private ScheduledSession session(
            UUID targetScheduleId,
            UUID topicId,
            LocalDate date,
            int slotIndex,
            int cycleRound,
            int cyclePosition,
            SessionStatus status
    ) {
        int startHour = slotIndex == 0 ? 19 : 21;
        OffsetDateTime start = ZonedDateTime.of(date, LocalTime.of(startHour, 0), SAO_PAULO).toOffsetDateTime();
        OffsetDateTime end = start.plusHours(1);
        return new ScheduledSession(
                UUID.randomUUID(),
                planId,
                targetScheduleId,
                topicId,
                date,
                slotIndex,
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
