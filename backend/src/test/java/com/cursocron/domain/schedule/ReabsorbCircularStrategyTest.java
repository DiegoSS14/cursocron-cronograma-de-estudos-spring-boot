package com.cursocron.domain.schedule;

import com.cursocron.domain.model.CalendarExceptionType;
import com.cursocron.domain.model.CyclicSchedule;
import com.cursocron.domain.model.CyclicSchedule.CycleSlot;
import com.cursocron.domain.model.ExecutionOutcome;
import com.cursocron.domain.model.ParetoBlock;
import com.cursocron.domain.model.RescheduleStrategy;
import com.cursocron.domain.model.ScheduleCalendarException;
import com.cursocron.domain.model.ScheduleSlotWindow;
import com.cursocron.domain.model.ScheduleStatus;
import com.cursocron.domain.model.ScheduledSession;
import com.cursocron.domain.model.SessionStatus;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

class ReabsorbCircularStrategyTest {

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-14T12:00:00Z");
    private static final OffsetDateTime FIXED_NOW = OffsetDateTime.ofInstant(FIXED_INSTANT, ZoneOffset.UTC);

    private CyclicScheduleEngine engine;
    private UUID planId;
    private UUID scheduleId;
    private StudyTopic topicA;
    private StudyTopic topicB;
    private StudyTopic topicC;
    private StudyTopic topicD;

    @BeforeEach
    void setUp() {
        engine = new DefaultCyclicScheduleEngine(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        planId = UUID.randomUUID();
        scheduleId = UUID.randomUUID();
        topicA = createTopic("Direito Administrativo", "Atos", TopicStatus.EM_ANDAMENTO);
        topicB = createTopic("Direito Constitucional", "Direitos Fundamentais", TopicStatus.NAO_INICIADO);
        topicC = createTopic("Português", "Sintaxe", TopicStatus.NAO_INICIADO);
        topicD = createTopic("TI", "APIs REST", TopicStatus.NAO_INICIADO);
    }

    @Test
    @DisplayName("REABSORB_CIRCULAR: Deve alocar no primeiro slot livre intermediário da volta atual sem tocar na volta corrente nem nas voltas futuras")
    void shouldAllocateInFirstIntermediateFreeSlotWithinCurrentRoundWithoutTouchingOtherSessions() {
        LocalDate mon = LocalDate.of(2026, 12, 14);
        LocalDate tue = LocalDate.of(2026, 12, 15);
        LocalDate wed = LocalDate.of(2026, 12, 16); // free intermediate slot (e.g. AVAILABLE exception or unallocated)
        LocalDate thu = LocalDate.of(2026, 12, 17);
        LocalDate fri = LocalDate.of(2026, 12, 18);

        CyclicSchedule schedule = buildSchedule(
                mon,
                Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
                List.of(new ScheduleSlotWindow(UUID.randomUUID(), 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false)),
                List.of(
                        new CycleSlot(UUID.randomUUID(), topicA.id(), 0),
                        new CycleSlot(UUID.randomUUID(), topicB.id(), 1),
                        new CycleSlot(UUID.randomUUID(), topicC.id(), 2)
                ),
                // Wed 12-16 was freed as an extra AVAILABLE day inside Round 1!
                List.of(new ScheduleCalendarException(
                        UUID.randomUUID(), wed, CalendarExceptionType.AVAILABLE, "Horário extra liberado"
                ))
        );

        ScheduledSession r1MonA = session(topicA.id(), mon, 0, 1, 0, SessionStatus.PENDENTE);
        ScheduledSession r1TueB = session(topicB.id(), tue, 0, 1, 1, SessionStatus.PENDENTE);
        ScheduledSession r1ThuC = session(topicC.id(), thu, 0, 1, 2, SessionStatus.PENDENTE);
        ScheduledSession r2FriA = session(topicA.id(), fri, 0, 2, 0, SessionStatus.PENDENTE);

        RescheduleOutcome outcome = engine.applyMissedSessionStrategy(
                schedule,
                List.of(topicA, topicB, topicC),
                List.of(r1MonA, r1TueB, r1ThuC, r2FriA),
                r1MonA.id(),
                RescheduleStrategy.REABSORB_CIRCULAR,
                mon,
                FIXED_NOW
        );

        assertThat(outcome.closedSession().status()).isEqualTo(SessionStatus.NAO_CONCLUIDO);
        assertThat(outcome.immutableLogEntry().outcome()).isEqualTo(ExecutionOutcome.NAO_CONCLUIDO);
        assertThat(outcome.immutableLogEntry().rescheduleStrategy()).isEqualTo(RescheduleStrategy.REABSORB_CIRCULAR);

        // Zero sessions removed — Round 1 (Tue B, Thu C) and Round 2 (Fri A) remain 100% untouched!
        assertThat(outcome.sessionsToRemove()).isEmpty();

        // Only 1 reabsorbed session inserted into the free Wed slot inside Round 1
        assertThat(outcome.sessionsToCreateOrUpdate()).hasSize(1);
        ScheduledSession reabsorbed = outcome.sessionsToCreateOrUpdate().getFirst();
        assertThat(reabsorbed.topicId()).isEqualTo(topicA.id());
        assertThat(reabsorbed.scheduledDate()).isEqualTo(wed);
        assertThat(reabsorbed.cycleRound()).isEqualTo(1);
        assertThat(reabsorbed.cyclePosition()).isEqualTo(0);
        assertThat(reabsorbed.isReabsorbed()).isTrue();
        assertThat(reabsorbed.reabsorbedOrder()).isEqualTo(1);
        assertThat(reabsorbed.status()).isEqualTo(SessionStatus.PENDENTE);
    }

    @Test
    @DisplayName("REABSORB_CIRCULAR: Quando não há slot livre intermediário, deve inserir ao final da volta atual preservando 100% a volta corrente e reprojetar apenas voltas futuras")
    void shouldAppendToEndOfCurrentRoundPreservingCurrentRoundAndCleanlyReprojectingFutureRounds() {
        LocalDate mon = LocalDate.of(2026, 12, 14);
        LocalDate tue = LocalDate.of(2026, 12, 15);
        LocalDate wed = LocalDate.of(2026, 12, 16);
        LocalDate thu = LocalDate.of(2026, 12, 17);
        LocalDate fri = LocalDate.of(2026, 12, 18);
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

        // Round 1: Mon(A), Tue(B), Wed(C) | Round 2: Thu(A), Fri(B), NextMon(C)
        ScheduledSession r1MonA = session(topicA.id(), mon, 0, 1, 0, SessionStatus.PENDENTE);
        ScheduledSession r1TueB = session(topicB.id(), tue, 0, 1, 1, SessionStatus.PENDENTE);
        ScheduledSession r1WedC = session(topicC.id(), wed, 0, 1, 2, SessionStatus.PENDENTE);
        ScheduledSession r2ThuA = session(topicA.id(), thu, 0, 2, 0, SessionStatus.PENDENTE);
        ScheduledSession r2FriB = session(topicB.id(), fri, 0, 2, 1, SessionStatus.PENDENTE);
        ScheduledSession r2MonC = session(topicC.id(), nextMon, 0, 2, 2, SessionStatus.PENDENTE);

        RescheduleOutcome outcome = engine.applyMissedSessionStrategy(
                schedule,
                List.of(topicA, topicB, topicC),
                List.of(r1MonA, r1TueB, r1WedC, r2ThuA, r2FriB, r2MonC),
                r1MonA.id(),
                RescheduleStrategy.REABSORB_CIRCULAR,
                mon,
                FIXED_NOW
        );

        // Current round sessions (Tue B, Wed C) MUST NOT be removed (zero domino effect in current round)
        assertThat(outcome.sessionsToRemove())
                .containsExactlyInAnyOrder(r2ThuA.id(), r2FriB.id(), r2MonC.id())
                .doesNotContain(r1TueB.id(), r1WedC.id(), r1MonA.id());

        // Created sessions: Reabsorbed A at Thu (end of Round 1), followed by clean Round 2 on Fri(A), NextMon(B), NextTue(C)
        assertThat(outcome.sessionsToCreateOrUpdate())
                .extracting(
                        ScheduledSession::topicId,
                        ScheduledSession::scheduledDate,
                        ScheduledSession::cycleRound,
                        ScheduledSession::isReabsorbed,
                        ScheduledSession::reabsorbedOrder
                )
                .containsExactly(
                        tuple(topicA.id(), thu, 1, true, 1),
                        tuple(topicA.id(), fri, 2, false, null),
                        tuple(topicB.id(), nextMon, 2, false, null),
                        tuple(topicC.id(), nextTue, 2, false, null)
                );
    }

    @Test
    @DisplayName("REABSORB_CIRCULAR: Múltiplos tópicos do mesmo dia reabsorvidos devem preservar ordem relativa FIFO (reabsorbedOrder)")
    void shouldPreserveRelativeFifoOrderWhenMultipleTopicsFromSameDayAreReabsorbed() {
        LocalDate mon = LocalDate.of(2026, 12, 14);
        LocalDate tue = LocalDate.of(2026, 12, 15);
        LocalDate wed = LocalDate.of(2026, 12, 16);
        LocalDate thu = LocalDate.of(2026, 12, 17);
        LocalDate fri = LocalDate.of(2026, 12, 18);

        // 2 slots per day; 4 topics in cycle -> Round 1 occupies Mon(0,1) and Tue(0,1); Round 2 occupies Wed(0,1) and Thu(0,1)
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
                        new CycleSlot(UUID.randomUUID(), topicC.id(), 2),
                        new CycleSlot(UUID.randomUUID(), topicD.id(), 3)
                ),
                List.of()
        );

        ScheduledSession r1Mon0A = session(topicA.id(), mon, 0, 1, 0, SessionStatus.PENDENTE);
        ScheduledSession r1Mon1B = session(topicB.id(), mon, 1, 1, 1, SessionStatus.PENDENTE);
        ScheduledSession r1Tue0C = session(topicC.id(), tue, 0, 1, 2, SessionStatus.PENDENTE);
        ScheduledSession r1Tue1D = session(topicD.id(), tue, 1, 1, 3, SessionStatus.PENDENTE);
        ScheduledSession r2Wed0A = session(topicA.id(), wed, 0, 2, 0, SessionStatus.PENDENTE);
        ScheduledSession r2Wed1B = session(topicB.id(), wed, 1, 2, 1, SessionStatus.PENDENTE);
        ScheduledSession r2Thu0C = session(topicC.id(), thu, 0, 2, 2, SessionStatus.PENDENTE);
        ScheduledSession r2Thu1D = session(topicD.id(), thu, 1, 2, 3, SessionStatus.PENDENTE);

        List<StudyTopic> topics = List.of(topicA, topicB, topicC, topicD);
        List<ScheduledSession> initial = List.of(
                r1Mon0A, r1Mon1B, r1Tue0C, r1Tue1D,
                r2Wed0A, r2Wed1B, r2Thu0C, r2Thu1D
        );

        // 1st miss: Mon slot 0 (A)
        RescheduleOutcome firstOutcome = engine.applyMissedSessionStrategy(
                schedule, topics, initial, r1Mon0A.id(), RescheduleStrategy.REABSORB_CIRCULAR, mon, FIXED_NOW
        );

        // Apply firstOutcome to build state before 2nd miss
        List<ScheduledSession> stateAfterFirst = applyOutcomeInMemory(initial, firstOutcome);

        // 2nd miss: Mon slot 1 (B)
        RescheduleOutcome secondOutcome = engine.applyMissedSessionStrategy(
                schedule, topics, stateAfterFirst, r1Mon1B.id(), RescheduleStrategy.REABSORB_CIRCULAR, mon, FIXED_NOW
        );

        List<ScheduledSession> finalState = applyOutcomeInMemory(stateAfterFirst, secondOutcome);

        // Tue C & Tue D remain untouched at their original slots & IDs!
        assertThat(finalState).contains(r1Tue0C, r1Tue1D);

        // Reabsorbed sessions in Round 1 preserve strict FIFO order: A (order 1) at Wed slot 0, B (order 2) at Wed slot 1
        List<ScheduledSession> reabsorbedSessions = finalState.stream()
                .filter(ScheduledSession::isReabsorbed)
                .toList();
        assertThat(reabsorbedSessions)
                .extracting(
                        ScheduledSession::topicId,
                        ScheduledSession::scheduledDate,
                        ScheduledSession::slotIndex,
                        ScheduledSession::cycleRound,
                        ScheduledSession::reabsorbedOrder
                )
                .containsExactly(
                        tuple(topicA.id(), wed, 0, 1, 1),
                        tuple(topicB.id(), wed, 1, 1, 2)
                );

        // Round 2 cleanly starts on Thu(0,1) -> Fri(0,1): A, B, C, D
        List<ScheduledSession> round2Sessions = finalState.stream()
                .filter(s -> s.cycleRound() == 2)
                .toList();
        assertThat(round2Sessions)
                .extracting(ScheduledSession::topicId, ScheduledSession::scheduledDate, ScheduledSession::slotIndex)
                .containsExactly(
                        tuple(topicA.id(), thu, 0),
                        tuple(topicB.id(), thu, 1),
                        tuple(topicC.id(), fri, 0),
                        tuple(topicD.id(), fri, 1)
                );
    }

    @Test
    @DisplayName("REABSORB_CIRCULAR (SC-004): Deve ser 100% determinístico em execuções repetidas")
    void shouldBeFullyDeterministicAcrossRepeatedRuns() {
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
                        new CycleSlot(UUID.randomUUID(), topicB.id(), 1)
                ),
                List.of()
        );

        ScheduledSession r1MonA = session(topicA.id(), mon, 0, 1, 0, SessionStatus.PENDENTE);
        ScheduledSession r1TueB = session(topicB.id(), tue, 0, 1, 1, SessionStatus.PENDENTE);
        ScheduledSession r2WedA = session(topicA.id(), wed, 0, 2, 0, SessionStatus.PENDENTE);
        ScheduledSession r2ThuB = session(topicB.id(), thu, 0, 2, 1, SessionStatus.PENDENTE);
        List<ScheduledSession> initial = List.of(r1MonA, r1TueB, r2WedA, r2ThuB);

        RescheduleOutcome run1 = engine.applyMissedSessionStrategy(
                schedule, List.of(topicA, topicB), initial, r1MonA.id(), RescheduleStrategy.REABSORB_CIRCULAR, mon, FIXED_NOW
        );
        RescheduleOutcome run2 = engine.applyMissedSessionStrategy(
                schedule, List.of(topicA, topicB), initial, r1MonA.id(), RescheduleStrategy.REABSORB_CIRCULAR, mon, FIXED_NOW
        );

        assertThat(run2.sessionsToRemove()).isEqualTo(run1.sessionsToRemove());
        assertThat(run2.sessionsToCreateOrUpdate()).hasSize(run1.sessionsToCreateOrUpdate().size());
        for (int i = 0; i < run1.sessionsToCreateOrUpdate().size(); i++) {
            ScheduledSession a = run1.sessionsToCreateOrUpdate().get(i);
            ScheduledSession b = run2.sessionsToCreateOrUpdate().get(i);
            assertThat(b.topicId()).isEqualTo(a.topicId());
            assertThat(b.scheduledDate()).isEqualTo(a.scheduledDate());
            assertThat(b.slotIndex()).isEqualTo(a.slotIndex());
            assertThat(b.cycleRound()).isEqualTo(a.cycleRound());
            assertThat(b.isReabsorbed()).isEqualTo(a.isReabsorbed());
            assertThat(b.reabsorbedOrder()).isEqualTo(a.reabsorbedOrder());
        }
    }

    private List<ScheduledSession> applyOutcomeInMemory(
            List<ScheduledSession> current,
            RescheduleOutcome outcome
    ) {
        List<ScheduledSession> next = new ArrayList<>();
        for (ScheduledSession s : current) {
            if (s.id().equals(outcome.closedSession().id())) {
                next.add(outcome.closedSession());
            } else if (!outcome.sessionsToRemove().contains(s.id())) {
                next.add(s);
            }
        }
        next.addAll(outcome.sessionsToCreateOrUpdate());
        return next;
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
                "Resolver questões + revisão",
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
                "Turno Principal — 80/20",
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
            UUID topicId,
            LocalDate date,
            int slotIndex,
            int cycleRound,
            int cyclePosition,
            SessionStatus status
    ) {
        int startHour = slotIndex == 0 ? 8 : 19;
        OffsetDateTime start = ZonedDateTime.of(date, LocalTime.of(startHour, 0), SAO_PAULO).toOffsetDateTime();
        OffsetDateTime end = start.plusHours(1);
        return new ScheduledSession(
                UUID.randomUUID(),
                planId,
                scheduleId,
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
