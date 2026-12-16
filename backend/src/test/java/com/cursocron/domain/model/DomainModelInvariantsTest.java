package com.cursocron.domain.model;

import com.cursocron.domain.exception.DomainValidationException;
import com.cursocron.domain.exception.HistoricalDataProtectedException;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DomainModelInvariantsTest {

    private final OffsetDateTime now = OffsetDateTime.of(2026, 12, 15, 19, 0, 0, 0, ZoneOffset.UTC);

    @Test
    void shouldRejectScheduledSessionWhenPlannedEndIsNotAfterPlannedStart() {
        assertThatThrownBy(() -> new ScheduledSession(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                LocalDate.of(2026, 12, 15),
                0,
                now,
                now,
                1,
                0,
                false,
                null,
                SessionStatus.PENDENTE,
                now,
                now
        )).isInstanceOf(DomainValidationException.class);

        assertThatThrownBy(() -> new ScheduledSession(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                LocalDate.of(2026, 12, 15),
                0,
                now,
                now.minusMinutes(10),
                1,
                0,
                false,
                null,
                SessionStatus.PENDENTE,
                now,
                now
        )).isInstanceOf(DomainValidationException.class);
    }

    @Test
    void shouldProtectTerminalScheduledSessionFromMutation() {
        ScheduledSession session = new ScheduledSession(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                LocalDate.of(2026, 12, 15),
                0,
                now,
                now.plusHours(1),
                1,
                0,
                false,
                null,
                SessionStatus.PENDENTE,
                now,
                now
        );

        ScheduledSession completed = session.markCompleted(now.plusHours(1));
        assertThat(completed.isTerminal()).isTrue();
        assertThatThrownBy(() -> completed.withPeriod(
                LocalDate.of(2026, 12, 16),
                now.plusDays(1),
                now.plusDays(1).plusHours(1),
                now.plusHours(2)
        )).isInstanceOf(HistoricalDataProtectedException.class);
    }

    @Test
    void shouldRejectExecutionLogWhenQuestionsCorrectExceedsQuestionsDone() {
        assertThatThrownBy(() -> new StudyExecutionLog(
                UUID.randomUUID(),
                UUID.randomUUID(),
                null,
                null,
                UUID.randomUUID(),
                "Português",
                "Crase",
                ParetoBlock.PRINCIPAL,
                null,
                ExecutionSource.PUNCTUAL_STUDY,
                null,
                null,
                now,
                now.plusMinutes(45),
                now.plusMinutes(45),
                ExecutionOutcome.CONCLUIDO,
                10,
                11,
                null,
                TopicStatus.EM_ANDAMENTO
        )).isInstanceOf(DomainValidationException.class);
    }

    @Test
    void shouldSupportMidnightCrossingDaySlotAndDateBounds() {
        UUID topicId = UUID.randomUUID();
        DaySlot mondayOvernight = new DaySlot(
                UUID.randomUUID(),
                DayOfWeek.MONDAY,
                0,
                LocalTime.of(23, 0),
                LocalTime.of(0, 30),
                true,
                topicId
        );
        DaySlot wednesdayOvernight = new DaySlot(
                UUID.randomUUID(),
                DayOfWeek.WEDNESDAY,
                0,
                LocalTime.of(23, 0),
                LocalTime.of(0, 30),
                true,
                topicId
        );
        assertThat(mondayOvernight.crossesMidnight()).isTrue();

        CyclicSchedule schedule = new CyclicSchedule(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "Turno Noite",
                ScheduleStatus.ATIVO,
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2027, 1, 11),
                ZoneId.of("America/Sao_Paulo"),
                List.of(mondayOvernight, wednesdayOvernight),
                List.of(),
                now,
                now
        );
        assertThat(schedule.isActiveOn(LocalDate.of(2026, 12, 14))).isTrue(); // Monday
        assertThat(schedule.isActiveOn(LocalDate.of(2026, 12, 15))).isFalse(); // Tuesday
        assertThat(schedule.isActiveOn(LocalDate.of(2027, 1, 12))).isFalse(); // After endDate
    }
}

