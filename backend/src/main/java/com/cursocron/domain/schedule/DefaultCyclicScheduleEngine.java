package com.cursocron.domain.schedule;

import com.cursocron.domain.exception.DomainValidationException;
import com.cursocron.domain.model.CyclicSchedule;
import com.cursocron.domain.model.CyclicSchedule.CycleSlot;
import com.cursocron.domain.model.RescheduleStrategy;
import com.cursocron.domain.model.ScheduleStatus;
import com.cursocron.domain.model.ScheduledSession;
import com.cursocron.domain.model.SessionStatus;
import com.cursocron.domain.model.StudyTopic;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

public class DefaultCyclicScheduleEngine implements CyclicScheduleEngine {

    private record DateSlotKey(LocalDate date, int slotIndex) {}

    private static final Comparator<ScheduledSession> CHRONOLOGICAL_SESSION_ORDER = Comparator
            .comparing(ScheduledSession::scheduledDate)
            .thenComparingInt(ScheduledSession::slotIndex)
            .thenComparing(ScheduledSession::plannedStartAt)
            .thenComparing(ScheduledSession::id);

    private static final Comparator<ScheduledSession> CONFLICT_ORDER = Comparator
            .comparing(ScheduledSession::plannedStartAt)
            .thenComparing(ScheduledSession::plannedEndAt)
            .thenComparing(ScheduledSession::id);

    private final Clock clock;

    public DefaultCyclicScheduleEngine() {
        this(Clock.systemUTC());
    }

    public DefaultCyclicScheduleEngine(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    @Override
    public List<ScheduledSession> projectFutureSessions(
            CyclicSchedule schedule,
            List<StudyTopic> planTopics,
            List<ScheduledSession> existingSessions,
            LocalDate anchorDate,
            LocalDate horizonEndDate
    ) {
        if (schedule == null) {
            throw new DomainValidationException("schedule", "Cronograma cíclico é obrigatório para projeção.");
        }
        if (anchorDate == null) {
            throw new DomainValidationException("anchorDate", "Data âncora de projeção é obrigatória.");
        }
        if (horizonEndDate == null) {
            throw new DomainValidationException("horizonEndDate", "Data limite de horizonte é obrigatória.");
        }
        if (horizonEndDate.isBefore(anchorDate)) {
            throw new DomainValidationException(
                    "horizonEndDate",
                    "Data limite de horizonte não pode ser anterior à data âncora."
            );
        }

        if (schedule.status() != ScheduleStatus.ATIVO) {
            return List.of();
        }

        LocalDate effectiveAnchor = anchorDate.isBefore(schedule.startDate())
                ? schedule.startDate()
                : anchorDate;

        if (horizonEndDate.isBefore(effectiveAnchor)) {
            return List.of();
        }

        Map<UUID, StudyTopic> topicById = (planTopics == null ? List.<StudyTopic>of() : planTopics).stream()
                .collect(Collectors.toMap(StudyTopic::id, Function.identity(), (a, b) -> a));

        List<CycleSlot> eligibleSlots = schedule.cycleSlots().stream()
                .sorted(Comparator.comparingInt(CycleSlot::slotOrder))
                .filter(slot -> {
                    StudyTopic topic = topicById.get(slot.topicId());
                    return topic != null && topic.isEligibleForCycleProjection();
                })
                .toList();

        if (eligibleSlots.isEmpty()) {
            return List.of();
        }

        List<ScheduledSession> scheduleExisting = (existingSessions == null ? List.<ScheduledSession>of() : existingSessions)
                .stream()
                .filter(s -> s.scheduleId().equals(schedule.id()))
                .toList();

        // Preserved sessions:
        // 1. ALL terminal sessions (CONCLUIDO | NAO_CONCLUIDO) regardless of date (immutable history - FR-009)
        // 2. All PENDENTE sessions strictly before effectiveAnchor (overdue or already projected before lazy extension)
        List<ScheduledSession> preservedSessions = scheduleExisting.stream()
                .filter(s -> s.isTerminal() || s.scheduledDate().isBefore(effectiveAnchor))
                .sorted(CHRONOLOGICAL_SESSION_ORDER)
                .toList();

        Set<DateSlotKey> occupiedSlots = new HashSet<>();
        for (ScheduledSession preserved : preservedSessions) {
            occupiedSlots.add(new DateSlotKey(preserved.scheduledDate(), preserved.slotIndex()));
        }

        // Determine deterministic starting point (cycleRound, index inside eligibleSlots)
        int currentRound = 1;
        int nextEligibleIndex = 0;

        ScheduledSession lastRegularPreserved = null;
        for (ScheduledSession preserved : preservedSessions) {
            if (!preserved.isReabsorbed()) {
                lastRegularPreserved = preserved;
            }
        }

        if (lastRegularPreserved != null) {
            int lastCyclePosition = lastRegularPreserved.cyclePosition();
            int foundIndex = -1;
            for (int i = 0; i < eligibleSlots.size(); i++) {
                if (eligibleSlots.get(i).slotOrder() > lastCyclePosition) {
                    foundIndex = i;
                    break;
                }
            }
            if (foundIndex >= 0) {
                currentRound = lastRegularPreserved.cycleRound();
                nextEligibleIndex = foundIndex;
            } else {
                currentRound = lastRegularPreserved.cycleRound() + 1;
                nextEligibleIndex = 0;
            }
        }

        List<AvailableSlotTimeline.SlotOccurrence> timeline =
                AvailableSlotTimeline.generate(schedule, effectiveAnchor, horizonEndDate);

        if (timeline.isEmpty()) {
            return List.of();
        }

        OffsetDateTime now = OffsetDateTime.now(clock);
        List<ScheduledSession> projected = new ArrayList<>();

        for (AvailableSlotTimeline.SlotOccurrence slot : timeline) {
            DateSlotKey key = new DateSlotKey(slot.scheduledDate(), slot.slotIndex());
            if (occupiedSlots.contains(key)) {
                continue;
            }

            CycleSlot cycleSlot = eligibleSlots.get(nextEligibleIndex);
            projected.add(new ScheduledSession(
                    UUID.randomUUID(),
                    schedule.planId(),
                    schedule.id(),
                    cycleSlot.topicId(),
                    slot.scheduledDate(),
                    slot.slotIndex(),
                    slot.plannedStartAt(),
                    slot.plannedEndAt(),
                    currentRound,
                    cycleSlot.slotOrder(),
                    false,
                    null,
                    SessionStatus.PENDENTE,
                    now,
                    now
            ));

            nextEligibleIndex++;
            if (nextEligibleIndex >= eligibleSlots.size()) {
                nextEligibleIndex = 0;
                currentRound++;
            }
        }

        return List.copyOf(projected);
    }

    @Override
    public RescheduleOutcome applyMissedSessionStrategy(
            CyclicSchedule schedule,
            List<StudyTopic> planTopics,
            List<ScheduledSession> scheduleSessions,
            UUID targetSessionId,
            RescheduleStrategy strategy,
            LocalDate referenceDate,
            OffsetDateTime now
    ) {
        throw new UnsupportedOperationException(
                "Estratégias de reagendamento de sessão não concluída (PUSH_QUEUE, REABSORB_CIRCULAR, KEEP_AS_IS) "
                        + "serão implementadas na US5 (Phase 7)."
        );
    }

    @Override
    public Map<UUID, List<UUID>> detectTimeConflicts(List<ScheduledSession> sessions) {
        if (sessions == null || sessions.size() < 2) {
            return Map.of();
        }

        List<ScheduledSession> sorted = sessions.stream()
                .filter(Objects::nonNull)
                .sorted(CONFLICT_ORDER)
                .toList();

        Map<UUID, List<UUID>> conflicts = new HashMap<>();

        for (int i = 0; i < sorted.size(); i++) {
            ScheduledSession first = sorted.get(i);
            for (int j = i + 1; j < sorted.size(); j++) {
                ScheduledSession second = sorted.get(j);
                if (first.id().equals(second.id())) {
                    continue;
                }
                // Since sorted by plannedStartAt ASC, once second.start >= first.end,
                // no subsequent session can overlap with first.
                if (!second.plannedStartAt().isBefore(first.plannedEndAt())) {
                    break;
                }
                // Half-open interval overlap: first.start < second.end && second.start < first.end
                if (first.plannedStartAt().isBefore(second.plannedEndAt())) {
                    conflicts.computeIfAbsent(first.id(), k -> new ArrayList<>()).add(second.id());
                    conflicts.computeIfAbsent(second.id(), k -> new ArrayList<>()).add(first.id());
                }
            }
        }

        if (conflicts.isEmpty()) {
            return Map.of();
        }

        Map<UUID, List<UUID>> immutableResult = new LinkedHashMap<>();
        for (ScheduledSession session : sorted) {
            List<UUID> ids = conflicts.get(session.id());
            if (ids != null && !ids.isEmpty()) {
                immutableResult.put(session.id(), List.copyOf(ids));
            }
        }
        return Map.copyOf(immutableResult);
    }
}

