package com.cursocron.domain.schedule;

import com.cursocron.domain.model.ScheduledSession;
import com.cursocron.domain.model.SessionStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TimeConflictDetectionTest {

    private static final ZoneOffset SP_OFFSET = ZoneOffset.ofHours(-3);
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 15, 10, 0, 0, 0, SP_OFFSET);

    private final CyclicScheduleEngine engine = new DefaultCyclicScheduleEngine();
    private final UUID planId = UUID.randomUUID();
    private final UUID scheduleA = UUID.randomUUID();
    private final UUID scheduleB = UUID.randomUUID();
    private final UUID topicId = UUID.randomUUID();

    @Test
    @DisplayName("Deve detectar sobreposição parcial entre duas sessões")
    void shouldDetectPartialOverlap() {
        ScheduledSession s1 = session(scheduleA, 2026, 12, 15, 19, 0, 2026, 12, 15, 20, 30);
        ScheduledSession s2 = session(scheduleB, 2026, 12, 15, 20, 0, 2026, 12, 15, 21, 0);

        Map<UUID, List<UUID>> conflicts = engine.detectTimeConflicts(List.of(s1, s2));

        assertThat(conflicts).containsOnlyKeys(s1.id(), s2.id());
        assertThat(conflicts.get(s1.id())).containsExactly(s2.id());
        assertThat(conflicts.get(s2.id())).containsExactly(s1.id());
    }

    @Test
    @DisplayName("Deve detectar sobreposição total (um evento contido em outro)")
    void shouldDetectTotalContainmentOverlap() {
        ScheduledSession outer = session(scheduleA, 2026, 12, 15, 18, 0, 2026, 12, 15, 22, 0);
        ScheduledSession inner = session(scheduleB, 2026, 12, 15, 19, 30, 2026, 12, 15, 20, 30);

        Map<UUID, List<UUID>> conflicts = engine.detectTimeConflicts(List.of(outer, inner));

        assertThat(conflicts).containsOnlyKeys(outer.id(), inner.id());
        assertThat(conflicts.get(outer.id())).containsExactly(inner.id());
        assertThat(conflicts.get(inner.id())).containsExactly(outer.id());
    }

    @Test
    @DisplayName("Eventos adjacentes (end == start) NÃO devem gerar conflito")
    void shouldNotFlagAdjacentSessionsAsConflict() {
        ScheduledSession first = session(scheduleA, 2026, 12, 15, 19, 0, 2026, 12, 15, 20, 0);
        ScheduledSession second = session(scheduleB, 2026, 12, 15, 20, 0, 2026, 12, 15, 21, 0);

        Map<UUID, List<UUID>> conflicts = engine.detectTimeConflicts(List.of(first, second));

        assertThat(conflicts).isEmpty();
    }

    @Test
    @DisplayName("Deve detectar conflito atravessando virada de meia-noite (D -> D+1)")
    void shouldDetectOverlapAcrossMidnight() {
        ScheduledSession lateNight = session(scheduleA, 2026, 12, 15, 23, 0, 2026, 12, 16, 0, 30);
        ScheduledSession earlyMorning = session(scheduleB, 2026, 12, 16, 0, 15, 2026, 12, 16, 1, 15);
        ScheduledSession laterMorning = session(scheduleB, 2026, 12, 16, 0, 30, 2026, 12, 16, 1, 30);

        Map<UUID, List<UUID>> conflicts = engine.detectTimeConflicts(List.of(lateNight, earlyMorning, laterMorning));

        assertThat(conflicts.get(lateNight.id())).containsExactly(earlyMorning.id());
        assertThat(conflicts.get(earlyMorning.id())).containsExactlyInAnyOrder(lateNight.id(), laterMorning.id());
        assertThat(conflicts.get(laterMorning.id())).containsExactly(earlyMorning.id());
    }

    @Test
    @DisplayName("Deve detectar conflito entre múltiplos cronogramas ativos mantendo todos os eventos intactos")
    void shouldDetectConflictsAcrossMultipleActiveSchedulesWithoutRemovingEvents() {
        UUID scheduleC = UUID.randomUUID();
        ScheduledSession morningA = session(scheduleA, 2026, 12, 15, 7, 0, 2026, 12, 15, 8, 30);
        ScheduledSession morningB = session(scheduleB, 2026, 12, 15, 8, 0, 2026, 12, 15, 9, 0);
        ScheduledSession morningC = session(scheduleC, 2026, 12, 15, 8, 15, 2026, 12, 15, 9, 30);
        ScheduledSession eveningA = session(scheduleA, 2026, 12, 15, 19, 0, 2026, 12, 15, 20, 0);

        Map<UUID, List<UUID>> conflicts = engine.detectTimeConflicts(List.of(morningA, morningB, morningC, eveningA));

        assertThat(conflicts).containsOnlyKeys(morningA.id(), morningB.id(), morningC.id());
        assertThat(conflicts).doesNotContainKey(eveningA.id());
        assertThat(conflicts.get(morningA.id())).containsExactly(morningB.id(), morningC.id());
        assertThat(conflicts.get(morningB.id())).containsExactly(morningA.id(), morningC.id());
        assertThat(conflicts.get(morningC.id())).containsExactly(morningA.id(), morningB.id());
    }

    private ScheduledSession session(
            UUID scheduleId,
            int startYear, int startMonth, int startDay, int startHour, int startMinute,
            int endYear, int endMonth, int endDay, int endHour, int endMinute
    ) {
        OffsetDateTime start = OffsetDateTime.of(startYear, startMonth, startDay, startHour, startMinute, 0, 0, SP_OFFSET);
        OffsetDateTime end = OffsetDateTime.of(endYear, endMonth, endDay, endHour, endMinute, 0, 0, SP_OFFSET);
        return new ScheduledSession(
                UUID.randomUUID(),
                planId,
                scheduleId,
                topicId,
                LocalDate.of(startYear, startMonth, startDay),
                0,
                start,
                end,
                1,
                0,
                false,
                null,
                SessionStatus.PENDENTE,
                NOW,
                NOW
        );
    }
}

