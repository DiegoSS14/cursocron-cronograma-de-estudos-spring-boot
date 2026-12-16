package com.cursocron.domain.schedule;

import com.cursocron.domain.model.CalendarExceptionType;
import com.cursocron.domain.model.CyclicSchedule;
import com.cursocron.domain.model.DaySlot;
import com.cursocron.domain.model.ExecutionOutcome;
import com.cursocron.domain.model.ParetoBlock;
import com.cursocron.domain.model.RescheduleStrategy;
import com.cursocron.domain.model.ScheduleCalendarException;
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
    private StudyTopic dominatedTopic;

    @BeforeEach
    void setUp() {
        engine = new DefaultCyclicScheduleEngine(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        planId = UUID.randomUUID();
        scheduleId = UUID.randomUUID();
        topicA = createTopic("Direito Administrativo", "Atos", TopicStatus.EM_ANDAMENTO);
        topicB = createTopic("Direito Constitucional", "Direitos Fundamentais", TopicStatus.NAO_INICIADO);
        topicC = createTopic("Português", "Sintaxe", TopicStatus.NAO_INICIADO);
        dominatedTopic = createTopic("TI", "APIs REST", TopicStatus.DOMINADO);
    }

    @Test
    @DisplayName("REABSORB_CIRCULAR: Deve alocar no primeiro slot livre do modelo <= endDate (ex.: exceção AVAILABLE ou slot de tópico DOMINADO) sem alterar nenhuma sessão existente")
    void shouldAllocateInFirstFreeModelSlotUpToEndDateWithoutTouchingExistingSessions() {
        LocalDate mon = LocalDate.of(2026, 12, 14);
        LocalDate tue = LocalDate.of(2026, 12, 15);
        LocalDate wedExtra = LocalDate.of(2026, 12, 16); // AVAILABLE exception borrowing MONDAY's slot
        LocalDate thu = LocalDate.of(2026, 12, 17);
        LocalDate fri = LocalDate.of(2026, 12, 18);

        CyclicSchedule schedule = new CyclicSchedule(
                scheduleId,
                planId,
                "Turno Principal — 80/20",
                ScheduleStatus.ATIVO,
                mon,
                LocalDate.of(2026, 12, 31),
                SAO_PAULO,
                List.of(
                        new DaySlot(UUID.randomUUID(), DayOfWeek.MONDAY, 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false, topicA.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.TUESDAY, 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false, topicB.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.THURSDAY, 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false, topicC.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.FRIDAY, 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false, topicA.id())
                ),
                List.of(new ScheduleCalendarException(
                        UUID.randomUUID(), wedExtra, CalendarExceptionType.AVAILABLE, "Horário extra liberado", DayOfWeek.MONDAY
                )),
                FIXED_NOW,
                FIXED_NOW
        );

        ScheduledSession r1MonA = session(topicA.id(), mon, 0, 1, 0, SessionStatus.PENDENTE);
        ScheduledSession r1TueB = session(topicB.id(), tue, 0, 1, 1, SessionStatus.PENDENTE);
        ScheduledSession r1ThuC = session(topicC.id(), thu, 0, 1, 2, SessionStatus.PENDENTE);
        ScheduledSession r1FriA = session(topicA.id(), fri, 0, 1, 3, SessionStatus.PENDENTE);

        RescheduleOutcome outcome = engine.applyMissedSessionStrategy(
                schedule,
                List.of(topicA, topicB, topicC),
                List.of(r1MonA, r1TueB, r1ThuC, r1FriA),
                r1MonA.id(),
                RescheduleStrategy.REABSORB_CIRCULAR,
                mon,
                FIXED_NOW
        );

        assertThat(outcome.closedSession().status()).isEqualTo(SessionStatus.NAO_CONCLUIDO);
        assertThat(outcome.immutableLogEntry().outcome()).isEqualTo(ExecutionOutcome.NAO_CONCLUIDO);
        assertThat(outcome.immutableLogEntry().rescheduleStrategy()).isEqualTo(RescheduleStrategy.REABSORB_CIRCULAR);
        assertThat(outcome.noSlotAvailable()).isFalse();
        assertThat(outcome.unplacedCount()).isZero();

        // Zero sessions removed — all existing sessions keep exact IDs & dates!
        assertThat(outcome.sessionsToRemove()).isEmpty();

        assertThat(outcome.sessionsToCreateOrUpdate()).hasSize(1);
        ScheduledSession reabsorbed = outcome.sessionsToCreateOrUpdate().getFirst();
        assertThat(reabsorbed.topicId()).isEqualTo(topicA.id());
        assertThat(reabsorbed.scheduledDate()).isEqualTo(wedExtra);
        assertThat(reabsorbed.isReabsorbed()).isTrue();
        assertThat(reabsorbed.reabsorbedOrder()).isEqualTo(1);
        assertThat(reabsorbed.status()).isEqualTo(SessionStatus.PENDENTE);
    }

    @Test
    @DisplayName("REABSORB_CIRCULAR: Deve aproveitar slots livres gerados por tópicos DOMINADO em ordem FIFO")
    void shouldReuseFreeSlotsFromDominatedTopicsInStrictFifoOrder() {
        LocalDate mon = LocalDate.of(2026, 12, 14);
        LocalDate tue = LocalDate.of(2026, 12, 15);
        LocalDate wed = LocalDate.of(2026, 12, 16);

        // Monday has 2 slots (A, B); Tuesday & Wednesday have slots configured with dominatedTopic (thus unoccupied in projected sessions!)
        CyclicSchedule schedule = new CyclicSchedule(
                scheduleId,
                planId,
                "Turno Principal — 80/20",
                ScheduleStatus.ATIVO,
                mon,
                LocalDate.of(2026, 12, 20),
                SAO_PAULO,
                List.of(
                        new DaySlot(UUID.randomUUID(), DayOfWeek.MONDAY, 0, LocalTime.of(8, 0), LocalTime.of(9, 0), false, topicA.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.MONDAY, 1, LocalTime.of(19, 0), LocalTime.of(20, 0), false, topicB.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.TUESDAY, 0, LocalTime.of(8, 0), LocalTime.of(9, 0), false, dominatedTopic.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.WEDNESDAY, 0, LocalTime.of(8, 0), LocalTime.of(9, 0), false, dominatedTopic.id())
                ),
                List.of(),
                FIXED_NOW,
                FIXED_NOW
        );

        ScheduledSession mon0A = session(topicA.id(), mon, 0, 1, 0, SessionStatus.PENDENTE);
        ScheduledSession mon1B = session(topicB.id(), mon, 1, 1, 1, SessionStatus.PENDENTE);
        List<StudyTopic> topics = List.of(topicA, topicB, dominatedTopic);
        List<ScheduledSession> initial = List.of(mon0A, mon1B);

        RescheduleOutcome firstOutcome = engine.applyMissedSessionStrategy(
                schedule, topics, initial, mon0A.id(), RescheduleStrategy.REABSORB_CIRCULAR, mon, FIXED_NOW
        );
        List<ScheduledSession> afterFirst = applyOutcomeInMemory(initial, firstOutcome);

        RescheduleOutcome secondOutcome = engine.applyMissedSessionStrategy(
                schedule, topics, afterFirst, mon1B.id(), RescheduleStrategy.REABSORB_CIRCULAR, mon, FIXED_NOW
        );
        List<ScheduledSession> finalState = applyOutcomeInMemory(afterFirst, secondOutcome);

        List<ScheduledSession> reabsorbed = finalState.stream()
                .filter(ScheduledSession::isReabsorbed)
                .toList();
        assertThat(reabsorbed)
                .extracting(
                        ScheduledSession::topicId,
                        ScheduledSession::scheduledDate,
                        ScheduledSession::reabsorbedOrder
                )
                .containsExactly(
                        tuple(topicA.id(), tue, 1),
                        tuple(topicB.id(), wed, 2)
                );
    }

    @Test
    @DisplayName("REABSORB_CIRCULAR (US1): Quando não há slot livre até endDate, deve comportar-se como KEEP_AS_IS e retornar noSlotAvailable = true")
    void shouldFallbackToKeepAsIsWithNoSlotAvailableWhenNoFreeSlotUpToEndDate() {
        LocalDate mon = LocalDate.of(2026, 12, 14);
        LocalDate tue = LocalDate.of(2026, 12, 15);
        LocalDate wedEnd = LocalDate.of(2026, 12, 16);

        CyclicSchedule schedule = new CyclicSchedule(
                scheduleId,
                planId,
                "Turno Principal — 80/20",
                ScheduleStatus.ATIVO,
                mon,
                wedEnd,
                SAO_PAULO,
                List.of(
                        new DaySlot(UUID.randomUUID(), DayOfWeek.MONDAY, 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false, topicA.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.TUESDAY, 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false, topicB.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.WEDNESDAY, 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false, topicC.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.THURSDAY, 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false, topicA.id())
                ),
                List.of(),
                FIXED_NOW,
                FIXED_NOW
        );

        // Every slot up to wedEnd is already occupied; Thursday is after endDate so it MUST NOT be used!
        ScheduledSession sMon = session(topicA.id(), mon, 0, 1, 0, SessionStatus.PENDENTE);
        ScheduledSession sTue = session(topicB.id(), tue, 0, 1, 1, SessionStatus.PENDENTE);
        ScheduledSession sWed = session(topicC.id(), wedEnd, 0, 1, 2, SessionStatus.PENDENTE);

        RescheduleOutcome outcome = engine.applyMissedSessionStrategy(
                schedule,
                List.of(topicA, topicB, topicC),
                List.of(sMon, sTue, sWed),
                sMon.id(),
                RescheduleStrategy.REABSORB_CIRCULAR,
                mon,
                FIXED_NOW
        );

        assertThat(outcome.closedSession().status()).isEqualTo(SessionStatus.NAO_CONCLUIDO);
        assertThat(outcome.sessionsToRemove()).isEmpty();
        assertThat(outcome.sessionsToCreateOrUpdate()).isEmpty();
        assertThat(outcome.noSlotAvailable()).isTrue();
        assertThat(outcome.unplacedCount()).isZero();
    }

    @Test
    @DisplayName("REABSORB_CIRCULAR (SC-004): Deve ser 100% determinístico em execuções repetidas")
    void shouldBeFullyDeterministicAcrossRepeatedRuns() {
        LocalDate mon = LocalDate.of(2026, 12, 14);
        LocalDate tue = LocalDate.of(2026, 12, 15);
        LocalDate wed = LocalDate.of(2026, 12, 16);

        CyclicSchedule schedule = new CyclicSchedule(
                scheduleId,
                planId,
                "Turno Principal — 80/20",
                ScheduleStatus.ATIVO,
                mon,
                LocalDate.of(2026, 12, 20),
                SAO_PAULO,
                List.of(
                        new DaySlot(UUID.randomUUID(), DayOfWeek.MONDAY, 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false, topicA.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.TUESDAY, 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false, topicB.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.WEDNESDAY, 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false, dominatedTopic.id())
                ),
                List.of(),
                FIXED_NOW,
                FIXED_NOW
        );

        ScheduledSession sMon = session(topicA.id(), mon, 0, 1, 0, SessionStatus.PENDENTE);
        ScheduledSession sTue = session(topicB.id(), tue, 0, 1, 1, SessionStatus.PENDENTE);
        List<ScheduledSession> initial = List.of(sMon, sTue);

        RescheduleOutcome run1 = engine.applyMissedSessionStrategy(
                schedule, List.of(topicA, topicB, dominatedTopic), initial, sMon.id(), RescheduleStrategy.REABSORB_CIRCULAR, mon, FIXED_NOW
        );
        RescheduleOutcome run2 = engine.applyMissedSessionStrategy(
                schedule, List.of(topicA, topicB, dominatedTopic), initial, sMon.id(), RescheduleStrategy.REABSORB_CIRCULAR, mon, FIXED_NOW
        );

        assertThat(run2.noSlotAvailable()).isEqualTo(run1.noSlotAvailable());
        assertThat(run2.sessionsToRemove()).isEqualTo(run1.sessionsToRemove());
        assertThat(run2.sessionsToCreateOrUpdate()).hasSize(1);
        ScheduledSession a = run1.sessionsToCreateOrUpdate().getFirst();
        ScheduledSession b = run2.sessionsToCreateOrUpdate().getFirst();
        assertThat(b.topicId()).isEqualTo(a.topicId());
        assertThat(b.scheduledDate()).isEqualTo(a.scheduledDate());
        assertThat(b.slotIndex()).isEqualTo(a.slotIndex());
        assertThat(b.isReabsorbed()).isTrue();
        assertThat(b.reabsorbedOrder()).isEqualTo(a.reabsorbedOrder());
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
