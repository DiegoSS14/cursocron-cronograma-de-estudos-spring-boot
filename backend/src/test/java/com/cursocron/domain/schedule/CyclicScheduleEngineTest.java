package com.cursocron.domain.schedule;

import com.cursocron.domain.exception.DomainValidationException;
import com.cursocron.domain.model.CalendarExceptionType;
import com.cursocron.domain.model.CyclicSchedule;
import com.cursocron.domain.model.DaySlot;
import com.cursocron.domain.model.ParetoBlock;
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
import java.util.List;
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
    @DisplayName("US3: Deve projetar modelo semanal fixo por dia da semana tratando dias vazios como indisponíveis e derivando cycleRound e cyclePosition")
    void shouldProjectFixedWeeklyPerDaySlotsIgnoringEmptyDaysWithDeterministicRoundAndPosition() {
        StudyTopic topicA = createTopic("Direito Adm", "Atos Administrativos", TopicStatus.NAO_INICIADO, false);
        StudyTopic topicB = createTopic("Português", "Interpretação", TopicStatus.EM_ANDAMENTO, false);
        StudyTopic topicC = createTopic("TI", "SQL e Modelagem", TopicStatus.NAO_INICIADO, false);

        // Monday: 1 slot (19:00-20:30, A); Saturday: 2 slots (08:00-09:30, B; 10:00-11:30, C); other days empty
        CyclicSchedule schedule = buildSchedule(
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 27), // 2 full weeks
                List.of(
                        new DaySlot(UUID.randomUUID(), DayOfWeek.MONDAY, 0, LocalTime.of(19, 0), LocalTime.of(20, 30), false, topicA.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.SATURDAY, 0, LocalTime.of(8, 0), LocalTime.of(9, 30), false, topicB.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.SATURDAY, 1, LocalTime.of(10, 0), LocalTime.of(11, 30), false, topicC.id())
                ),
                List.of()
        );

        List<ScheduledSession> firstRun = engine.projectFutureSessions(
                schedule,
                List.of(topicA, topicB, topicC),
                List.of(),
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2027, 3, 1) // beyond endDate -> must clamp at 2026-12-27!
        );

        List<ScheduledSession> secondRun = engine.projectFutureSessions(
                schedule,
                List.of(topicA, topicB, topicC),
                List.of(),
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2027, 3, 1)
        );

        assertThat(firstRun).hasSize(6); // 2 weeks * 3 weekly slots
        assertThat(firstRun).extracting(ScheduledSession::scheduledDate).containsExactly(
                LocalDate.of(2026, 12, 14), // Mon W1
                LocalDate.of(2026, 12, 19), // Sat W1 slot 0
                LocalDate.of(2026, 12, 19), // Sat W1 slot 1
                LocalDate.of(2026, 12, 21), // Mon W2
                LocalDate.of(2026, 12, 26), // Sat W2 slot 0
                LocalDate.of(2026, 12, 26)  // Sat W2 slot 1
        );
        assertThat(firstRun).extracting(ScheduledSession::topicId).containsExactly(
                topicA.id(), topicB.id(), topicC.id(),
                topicA.id(), topicB.id(), topicC.id()
        );
        assertThat(firstRun).extracting(ScheduledSession::slotIndex).containsExactly(0, 0, 1, 0, 0, 1);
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
    @DisplayName("US3: Deve respeitar exceções BLOCKED e AVAILABLE (usando sourceDayOfWeek quando o dia extra não possui slots)")
    void shouldRespectBlockedAndAvailableExceptionsWithSourceDayOfWeek() {
        StudyTopic topicA = createTopic("Direito", "Constitucional", TopicStatus.NAO_INICIADO, false);
        StudyTopic topicB = createTopic("Português", "Crase", TopicStatus.NAO_INICIADO, false);

        // Normal days: Mon (1 slot: A), Wed (1 slot: A), Sat (2 slots: A, B)
        // Exceptions: Wed 2026-12-16 BLOCKED; Sun 2026-12-20 AVAILABLE copying SATURDAY's 2 slots!
        CyclicSchedule schedule = buildSchedule(
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 20),
                List.of(
                        new DaySlot(UUID.randomUUID(), DayOfWeek.MONDAY, 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false, topicA.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.WEDNESDAY, 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false, topicA.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.SATURDAY, 0, LocalTime.of(8, 0), LocalTime.of(9, 0), false, topicA.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.SATURDAY, 1, LocalTime.of(10, 0), LocalTime.of(11, 0), false, topicB.id())
                ),
                List.of(
                        new ScheduleCalendarException(UUID.randomUUID(), LocalDate.of(2026, 12, 16), CalendarExceptionType.BLOCKED, "Feriado", null),
                        new ScheduleCalendarException(UUID.randomUUID(), LocalDate.of(2026, 12, 20), CalendarExceptionType.AVAILABLE, "Domingo extra", DayOfWeek.SATURDAY)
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
                // Wed 16 skipped (BLOCKED)
                LocalDate.of(2026, 12, 19), // Sat slot 0
                LocalDate.of(2026, 12, 19), // Sat slot 1
                LocalDate.of(2026, 12, 20), // Sun AVAILABLE -> Sat slot 0
                LocalDate.of(2026, 12, 20)  // Sun AVAILABLE -> Sat slot 1
        );
        assertThat(sessions).extracting(ScheduledSession::topicId).containsExactly(
                topicA.id(), topicA.id(), topicB.id(), topicA.id(), topicB.id()
        );
    }

    @Test
    @DisplayName("Deve projetar virada de meia-noite (crossesMidnight = true) no último dia (endDate) com plannedEndAt em D+1")
    void shouldProjectMidnightCrossingSlotOnEndDateWithEndAtNextDay() {
        StudyTopic topicA = createTopic("TI", "Segurança & OWASP", TopicStatus.NAO_INICIADO, false);

        CyclicSchedule schedule = buildSchedule(
                LocalDate.of(2026, 12, 15),
                LocalDate.of(2026, 12, 15),
                List.of(new DaySlot(UUID.randomUUID(), DayOfWeek.TUESDAY, 0, LocalTime.of(23, 0), LocalTime.of(0, 30), true, topicA.id())),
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
    @DisplayName("US3: Deve pular tópicos DOMINADO e arquivados sem deslocar slots irmãos do mesmo dia")
    void shouldSkipIneligibleTopicsWithoutShiftingSiblingSlots() {
        StudyTopic topicA = createTopic("Direito", "Atos", TopicStatus.EM_ANDAMENTO, false);
        StudyTopic topicB = createTopic("Direito", "Licitações", TopicStatus.DOMINADO, false); // DOMINADO
        StudyTopic topicC = createTopic("Português", "Sintaxe", TopicStatus.NAO_INICIADO, true); // archived
        StudyTopic topicD = createTopic("TI", "Redes", TopicStatus.NAO_INICIADO, false);

        // Monday has 3 slots: pos 0 (DOMINADO B), pos 1 (active A), pos 2 (archived C); Tuesday has pos 0 (active D)
        CyclicSchedule schedule = buildSchedule(
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 15),
                List.of(
                        new DaySlot(UUID.randomUUID(), DayOfWeek.MONDAY, 0, LocalTime.of(8, 0), LocalTime.of(9, 0), false, topicB.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.MONDAY, 1, LocalTime.of(19, 0), LocalTime.of(20, 0), false, topicA.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.MONDAY, 2, LocalTime.of(20, 30), LocalTime.of(21, 30), false, topicC.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.TUESDAY, 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false, topicD.id())
                ),
                List.of()
        );

        List<ScheduledSession> projected = engine.projectFutureSessions(
                schedule,
                List.of(topicA, topicB, topicC, topicD),
                List.of(),
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 15)
        );

        // Monday emits ONLY pos 1 (19:00-20:00, topicA) keeping slotIndex = 1!
        assertThat(projected).hasSize(2);
        assertThat(projected.get(0).scheduledDate()).isEqualTo(LocalDate.of(2026, 12, 14));
        assertThat(projected.get(0).slotIndex()).isEqualTo(1);
        assertThat(projected.get(0).topicId()).isEqualTo(topicA.id());
        assertThat(projected.get(1).scheduledDate()).isEqualTo(LocalDate.of(2026, 12, 15));
        assertThat(projected.get(1).slotIndex()).isEqualTo(0);
        assertThat(projected.get(1).topicId()).isEqualTo(topicD.id());

        // Reactivate topicB -> Monday now emits pos 0 (B) and pos 1 (A)
        StudyTopic reactivatedB = topicB.withStatus(TopicStatus.EM_ANDAMENTO, FIXED_NOW);
        List<ScheduledSession> reprojected = engine.projectFutureSessions(
                schedule,
                List.of(topicA, reactivatedB, topicC, topicD),
                List.of(),
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 15)
        );
        assertThat(reprojected).extracting(ScheduledSession::topicId)
                .containsExactly(reactivatedB.id(), topicA.id(), topicD.id());
    }

    @Test
    @DisplayName("Deve preservar 100% sessões CONCLUIDO e NAO_CONCLUIDO sem sobrescrever slots ocupados")
    void shouldPreserveTerminalSessionsWithoutOverwritingOccupiedSlots() {
        StudyTopic topicA = createTopic("Direito", "Tópico A", TopicStatus.EM_ANDAMENTO, false);
        StudyTopic topicB = createTopic("Português", "Tópico B", TopicStatus.EM_ANDAMENTO, false);
        StudyTopic topicC = createTopic("TI", "Tópico C", TopicStatus.NAO_INICIADO, false);

        CyclicSchedule schedule = buildSchedule(
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 18),
                List.of(
                        new DaySlot(UUID.randomUUID(), DayOfWeek.MONDAY, 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false, topicA.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.TUESDAY, 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false, topicB.id()),
                        new DaySlot(UUID.randomUUID(), DayOfWeek.WEDNESDAY, 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false, topicC.id())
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

        List<ScheduledSession> projected = engine.projectFutureSessions(
                schedule,
                List.of(topicA, topicB, topicC),
                List.of(completedMon, missedTue),
                LocalDate.of(2026, 12, 15),
                LocalDate.of(2026, 12, 18)
        );

        assertThat(projected).hasSize(1);
        assertThat(projected.getFirst().scheduledDate()).isEqualTo(LocalDate.of(2026, 12, 16));
        assertThat(projected.getFirst().topicId()).isEqualTo(topicC.id());
    }

    @Test
    @DisplayName("Deve validar cronograma ativo sem slots e retornar vazio quando todos os tópicos são inelegíveis")
    void shouldValidateEmptyActiveScheduleAndHandleNoEligibleTopics() {
        assertThatThrownBy(() -> buildSchedule(
                LocalDate.of(2026, 12, 15),
                LocalDate.of(2026, 12, 31),
                List.of(),
                List.of()
        )).isInstanceOf(DomainValidationException.class);

        StudyTopic mastered = createTopic("Direito", "Dominado", TopicStatus.DOMINADO, false);
        CyclicSchedule schedule = buildSchedule(
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 28),
                List.of(new DaySlot(UUID.randomUUID(), DayOfWeek.MONDAY, 0, LocalTime.of(19, 0), LocalTime.of(20, 0), false, mastered.id())),
                List.of()
        );

        assertThat(engine.projectFutureSessions(
                schedule,
                List.of(mastered),
                List.of(),
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 28)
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
            LocalDate endDate,
            List<DaySlot> daySlots,
            List<ScheduleCalendarException> exceptions
    ) {
        return new CyclicSchedule(
                scheduleId,
                planId,
                "Turno Padrão",
                ScheduleStatus.ATIVO,
                startDate,
                endDate,
                SAO_PAULO,
                daySlots,
                exceptions,
                FIXED_NOW,
                FIXED_NOW
        );
    }
}
