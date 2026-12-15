package com.cursocron.domain.schedule;

import com.cursocron.domain.exception.DomainValidationException;
import com.cursocron.domain.model.CalendarExceptionType;
import com.cursocron.domain.model.CyclicSchedule;
import com.cursocron.domain.model.CyclicSchedule.CycleSlot;
import com.cursocron.domain.model.ParetoBlock;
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
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CyclicScheduleEngineTest {

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-15T12:00:00Z");
    private static final OffsetDateTime FIXED_NOW = OffsetDateTime.ofInstant(FIXED_INSTANT, ZoneOffset.UTC);

    private CyclicScheduleEngine engine;
    private UUID planId;
    private UUID scheduleId;

    @BeforeEach
    void setUp() {
        engine = new DefaultCyclicScheduleEngine(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        planId = UUID.randomUUID();
        scheduleId = UUID.randomUUID();
    }

    @Test
    @DisplayName("Deve projetar rotação determinística multi-slots respeitando available_days_mask")
    void shouldProjectDeterministicMultiSlotRotationRespectingAvailableDaysMask() {
        StudyTopic topicA = createTopic("Direito Adm", "Atos Administrativos", TopicStatus.NAO_INICIADO, false);
        StudyTopic topicB = createTopic("Português", "Interpretação", TopicStatus.EM_ANDAMENTO, false);
        StudyTopic topicC = createTopic("TI", "SQL e Modelagem", TopicStatus.NAO_INICIADO, false);

        // Monday (2026-12-14), Wednesday (2026-12-16), Friday (2026-12-18) — 2 slots/day
        CyclicSchedule schedule = buildSchedule(
                LocalDate.of(2026, 12, 14),
                Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
                List.of(
                        new ScheduleSlotWindow(UUID.randomUUID(), 0, LocalTime.of(8, 0), LocalTime.of(9, 30), false),
                        new ScheduleSlotWindow(UUID.randomUUID(), 1, LocalTime.of(19, 0), LocalTime.of(20, 30), false)
                ),
                List.of(
                        new CycleSlot(UUID.randomUUID(), topicA.id(), 0),
                        new CycleSlot(UUID.randomUUID(), topicB.id(), 1),
                        new CycleSlot(UUID.randomUUID(), topicC.id(), 2)
                ),
                List.of()
        );

        List<ScheduledSession> firstRun = engine.projectFutureSessions(
                schedule,
                List.of(topicA, topicB, topicC),
                List.of(),
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 20)
        );

        List<ScheduledSession> secondRun = engine.projectFutureSessions(
                schedule,
                List.of(topicA, topicB, topicC),
                List.of(),
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 20)
        );

        assertThat(firstRun).hasSize(6); // 3 days * 2 slots
        assertThat(firstRun).extracting(ScheduledSession::scheduledDate).containsExactly(
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 16),
                LocalDate.of(2026, 12, 16),
                LocalDate.of(2026, 12, 18),
                LocalDate.of(2026, 12, 18)
        );
        assertThat(firstRun).extracting(ScheduledSession::topicId).containsExactly(
                topicA.id(), topicB.id(), topicC.id(),
                topicA.id(), topicB.id(), topicC.id()
        );
        assertThat(firstRun).extracting(ScheduledSession::cycleRound).containsExactly(1, 1, 1, 2, 2, 2);
        assertThat(firstRun).extracting(ScheduledSession::cyclePosition).containsExactly(0, 1, 2, 0, 1, 2);

        // 100% deterministic across repeated invocations
        for (int i = 0; i < firstRun.size(); i++) {
            assertThat(secondRun.get(i).scheduledDate()).isEqualTo(firstRun.get(i).scheduledDate());
            assertThat(secondRun.get(i).slotIndex()).isEqualTo(firstRun.get(i).slotIndex());
            assertThat(secondRun.get(i).topicId()).isEqualTo(firstRun.get(i).topicId());
            assertThat(secondRun.get(i).plannedStartAt()).isEqualTo(firstRun.get(i).plannedStartAt());
            assertThat(secondRun.get(i).plannedEndAt()).isEqualTo(firstRun.get(i).plannedEndAt());
            assertThat(secondRun.get(i).cycleRound()).isEqualTo(firstRun.get(i).cycleRound());
            assertThat(secondRun.get(i).cyclePosition()).isEqualTo(firstRun.get(i).cyclePosition());
        }
    }

    @Test
    @DisplayName("Deve respeitar exceções BLOCKED e AVAILABLE sobrescrevendo a máscara semanal")
    void shouldRespectBlockedAndAvailableCalendarExceptions() {
        StudyTopic topicA = createTopic("Direito", "Constitucional", TopicStatus.NAO_INICIADO, false);
        StudyTopic topicB = createTopic("Português", "Crase", TopicStatus.NAO_INICIADO, false);

        // Normal days: Mon..Fri. Exception: Wed 2026-12-16 BLOCKED, Sat 2026-12-19 AVAILABLE
        CyclicSchedule schedule = buildSchedule(
                LocalDate.of(2026, 12, 14),
                Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
                List.of(new ScheduleSlotWindow(UUID.randomUUID(), 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false)),
                List.of(
                        new CycleSlot(UUID.randomUUID(), topicA.id(), 0),
                        new CycleSlot(UUID.randomUUID(), topicB.id(), 1)
                ),
                List.of(
                        new ScheduleCalendarException(UUID.randomUUID(), LocalDate.of(2026, 12, 16), CalendarExceptionType.BLOCKED, "Feriado"),
                        new ScheduleCalendarException(UUID.randomUUID(), LocalDate.of(2026, 12, 19), CalendarExceptionType.AVAILABLE, "Plantão extra")
                )
        );

        List<ScheduledSession> sessions = engine.projectFutureSessions(
                schedule,
                List.of(topicA, topicB),
                List.of(),
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 20)
        );

        assertThat(sessions).extracting(ScheduledSession::scheduledDate).containsExactly(
                LocalDate.of(2026, 12, 14), // Mon
                LocalDate.of(2026, 12, 15), // Tue
                // Wed 16 skipped (BLOCKED)
                LocalDate.of(2026, 12, 17), // Thu
                LocalDate.of(2026, 12, 18), // Fri
                LocalDate.of(2026, 12, 19)  // Sat included (AVAILABLE)
        );
    }

    @Test
    @DisplayName("Deve projetar virada de meia-noite (crossesMidnight = true) com plannedEndAt em D+1")
    void shouldProjectMidnightCrossingSlotWithEndAtNextDay() {
        StudyTopic topicA = createTopic("TI", "Segurança & OWASP", TopicStatus.NAO_INICIADO, false);

        CyclicSchedule schedule = buildSchedule(
                LocalDate.of(2026, 12, 15),
                Set.of(DayOfWeek.TUESDAY),
                List.of(new ScheduleSlotWindow(UUID.randomUUID(), 0, LocalTime.of(23, 0), LocalTime.of(0, 30), true)),
                List.of(new CycleSlot(UUID.randomUUID(), topicA.id(), 0)),
                List.of()
        );

        List<ScheduledSession> sessions = engine.projectFutureSessions(
                schedule,
                List.of(topicA),
                List.of(),
                LocalDate.of(2026, 12, 15),
                LocalDate.of(2026, 12, 15)
        );

        assertThat(sessions).hasSize(1);
        ScheduledSession session = sessions.getFirst();
        assertThat(session.scheduledDate()).isEqualTo(LocalDate.of(2026, 12, 15));
        assertThat(session.plannedStartAt()).isEqualTo(
                ZonedDateTime.of(2026, 12, 15, 23, 0, 0, 0, SAO_PAULO).toOffsetDateTime()
        );
        assertThat(session.plannedEndAt()).isEqualTo(
                ZonedDateTime.of(2026, 12, 16, 0, 30, 0, 0, SAO_PAULO).toOffsetDateTime()
        );
        assertThat(session.plannedEndAt()).isAfter(session.plannedStartAt());
    }

    @Test
    @DisplayName("FR-008: Deve excluir tópicos DOMINADO e arquivados das projeções futuras e reincluir ao reativar")
    void shouldExcludeDominatedAndArchivedTopicsAndReincludeOnReactivation() {
        StudyTopic topicA = createTopic("Direito", "Atos", TopicStatus.EM_ANDAMENTO, false);
        StudyTopic topicB = createTopic("Direito", "Licitações", TopicStatus.DOMINADO, false);
        StudyTopic topicC = createTopic("Português", "Sintaxe", TopicStatus.NAO_INICIADO, true); // archived
        StudyTopic topicD = createTopic("TI", "Redes", TopicStatus.NAO_INICIADO, false);

        CyclicSchedule schedule = buildSchedule(
                LocalDate.of(2026, 12, 14),
                Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY),
                List.of(new ScheduleSlotWindow(UUID.randomUUID(), 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false)),
                List.of(
                        new CycleSlot(UUID.randomUUID(), topicA.id(), 0),
                        new CycleSlot(UUID.randomUUID(), topicB.id(), 1),
                        new CycleSlot(UUID.randomUUID(), topicC.id(), 2),
                        new CycleSlot(UUID.randomUUID(), topicD.id(), 3)
                ),
                List.of()
        );

        List<ScheduledSession> projected = engine.projectFutureSessions(
                schedule,
                List.of(topicA, topicB, topicC, topicD),
                List.of(),
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 17)
        );

        assertThat(projected).extracting(ScheduledSession::topicId)
                .containsExactly(topicA.id(), topicD.id(), topicA.id(), topicD.id());

        // Reactivate topicB (DOMINADO -> EM_ANDAMENTO)
        StudyTopic reactivatedB = topicB.withStatus(TopicStatus.EM_ANDAMENTO, FIXED_NOW);
        List<ScheduledSession> reprojected = engine.projectFutureSessions(
                schedule,
                List.of(topicA, reactivatedB, topicC, topicD),
                List.of(),
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 17)
        );

        assertThat(reprojected).extracting(ScheduledSession::topicId)
                .containsExactly(topicA.id(), reactivatedB.id(), topicD.id(), topicA.id());
    }

    @Test
    @DisplayName("FR-009: Deve preservar 100% sessões CONCLUIDO e NAO_CONCLUIDO e continuar rotação a partir da última preservada")
    void shouldPreserveTerminalSessionsAndContinueCycleFromLastPreserved() {
        StudyTopic topicA = createTopic("Direito", "Tópico A", TopicStatus.EM_ANDAMENTO, false);
        StudyTopic topicB = createTopic("Português", "Tópico B", TopicStatus.EM_ANDAMENTO, false);
        StudyTopic topicC = createTopic("TI", "Tópico C", TopicStatus.NAO_INICIADO, false);

        CyclicSchedule schedule = buildSchedule(
                LocalDate.of(2026, 12, 14),
                Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
                List.of(new ScheduleSlotWindow(UUID.randomUUID(), 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false)),
                List.of(
                        new CycleSlot(UUID.randomUUID(), topicA.id(), 0),
                        new CycleSlot(UUID.randomUUID(), topicB.id(), 1),
                        new CycleSlot(UUID.randomUUID(), topicC.id(), 2)
                ),
                List.of()
        );

        ScheduledSession completedMon = new ScheduledSession(
                UUID.randomUUID(), planId, scheduleId, topicA.id(),
                LocalDate.of(2026, 12, 14), 0,
                ZonedDateTime.of(2026, 12, 14, 19, 0, 0, 0, SAO_PAULO).toOffsetDateTime(),
                ZonedDateTime.of(2026, 12, 14, 20, 0, 0, 0, SAO_PAULO).toOffsetDateTime(),
                1, 0, false, null, SessionStatus.CONCLUIDO, FIXED_NOW, FIXED_NOW
        );
        ScheduledSession missedTue = new ScheduledSession(
                UUID.randomUUID(), planId, scheduleId, topicB.id(),
                LocalDate.of(2026, 12, 15), 0,
                ZonedDateTime.of(2026, 12, 15, 19, 0, 0, 0, SAO_PAULO).toOffsetDateTime(),
                ZonedDateTime.of(2026, 12, 15, 20, 0, 0, 0, SAO_PAULO).toOffsetDateTime(),
                1, 1, false, null, SessionStatus.NAO_CONCLUIDO, FIXED_NOW, FIXED_NOW
        );
        // Even if anchorDate is 2026-12-15, missedTue is terminal so 2026-12-15 slot 0 must NOT be overwritten
        ScheduledSession oldPendingWed = new ScheduledSession(
                UUID.randomUUID(), planId, scheduleId, topicC.id(),
                LocalDate.of(2026, 12, 16), 0,
                ZonedDateTime.of(2026, 12, 16, 19, 0, 0, 0, SAO_PAULO).toOffsetDateTime(),
                ZonedDateTime.of(2026, 12, 16, 20, 0, 0, 0, SAO_PAULO).toOffsetDateTime(),
                1, 2, false, null, SessionStatus.PENDENTE, FIXED_NOW, FIXED_NOW
        );

        List<ScheduledSession> projected = engine.projectFutureSessions(
                schedule,
                List.of(topicA, topicB, topicC),
                List.of(completedMon, missedTue, oldPendingWed),
                LocalDate.of(2026, 12, 15),
                LocalDate.of(2026, 12, 18)
        );

        // Tue 15 is occupied by missedTue -> skipped; Wed 16 gets C (round 1, pos 2), Thu 17 gets A (round 2, pos 0), Fri 18 gets B (round 2, pos 1)
        assertThat(projected).extracting(ScheduledSession::scheduledDate).containsExactly(
                LocalDate.of(2026, 12, 16),
                LocalDate.of(2026, 12, 17),
                LocalDate.of(2026, 12, 18)
        );
        assertThat(projected).extracting(ScheduledSession::topicId).containsExactly(
                topicC.id(), topicA.id(), topicB.id()
        );
        assertThat(projected).extracting(ScheduledSession::cycleRound).containsExactly(1, 2, 2);
        assertThat(projected).allSatisfy(s -> assertThat(s.status()).isEqualTo(SessionStatus.PENDENTE));
    }

    @Test
    @DisplayName("Deve validar cronograma sem dias disponíveis e lidar sem falhas quando não houver tópicos elegíveis")
    void shouldValidateNoAvailableDaysAndHandleNoEligibleTopics() {
        // 1. Domain validation rejects empty availableDaysMask (0)
        assertThatThrownBy(() -> CyclicSchedule.toBitmask(Set.of()))
                .isInstanceOf(DomainValidationException.class);

        // 2. Domain validation rejects active schedule with empty cycleSlots
        assertThatThrownBy(() -> buildSchedule(
                LocalDate.of(2026, 12, 15),
                Set.of(DayOfWeek.MONDAY),
                List.of(new ScheduleSlotWindow(UUID.randomUUID(), 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false)),
                List.of(),
                List.of()
        )).isInstanceOf(DomainValidationException.class);

        // 3. When all topics in cycle are DOMINADO or archived, projection returns empty list gracefully
        StudyTopic mastered = createTopic("Direito", "Dominado", TopicStatus.DOMINADO, false);
        CyclicSchedule schedule = buildSchedule(
                LocalDate.of(2026, 12, 14),
                Set.of(DayOfWeek.MONDAY),
                List.of(new ScheduleSlotWindow(UUID.randomUUID(), 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false)),
                List.of(new CycleSlot(UUID.randomUUID(), mastered.id(), 0)),
                List.of()
        );

        List<ScheduledSession> sessions = engine.projectFutureSessions(
                schedule,
                List.of(mastered),
                List.of(),
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 28)
        );
        assertThat(sessions).isEmpty();

        // 4. When all available days in range are BLOCKED by exceptions, returns empty list gracefully
        StudyTopic active = createTopic("Direito", "Ativo", TopicStatus.NAO_INICIADO, false);
        CyclicSchedule allBlockedSchedule = buildSchedule(
                LocalDate.of(2026, 12, 14),
                Set.of(DayOfWeek.MONDAY),
                List.of(new ScheduleSlotWindow(UUID.randomUUID(), 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false)),
                List.of(new CycleSlot(UUID.randomUUID(), active.id(), 0)),
                List.of(new ScheduleCalendarException(UUID.randomUUID(), LocalDate.of(2026, 12, 14), CalendarExceptionType.BLOCKED, "Feriado"))
        );

        assertThat(engine.projectFutureSessions(
                allBlockedSchedule,
                List.of(active),
                List.of(),
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 18)
        )).isEmpty();
    }

    private StudyTopic createTopic(String subject, String title, TopicStatus status, boolean archived) {
        return new StudyTopic(
                UUID.randomUUID(),
                planId,
                ParetoBlock.PRINCIPAL,
                subject,
                title,
                TopicPriority.ALTA,
                0,
                "Resolver 30 questões comentadas",
                100,
                status,
                archived,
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
                "Turno Padrão",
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
}

