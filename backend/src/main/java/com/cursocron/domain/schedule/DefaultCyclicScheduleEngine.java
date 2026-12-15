package com.cursocron.domain.schedule;

import com.cursocron.domain.exception.DomainValidationException;
import com.cursocron.domain.exception.HistoricalDataProtectedException;
import com.cursocron.domain.exception.ResourceNotFoundException;
import com.cursocron.domain.model.CyclicSchedule;
import com.cursocron.domain.model.CyclicSchedule.CycleSlot;
import com.cursocron.domain.model.ExecutionOutcome;
import com.cursocron.domain.model.ExecutionSource;
import com.cursocron.domain.model.RescheduleStrategy;
import com.cursocron.domain.model.ScheduleStatus;
import com.cursocron.domain.model.ScheduledSession;
import com.cursocron.domain.model.SessionStatus;
import com.cursocron.domain.model.StudyExecutionLog;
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
        if (schedule == null) {
            throw new DomainValidationException("schedule", "Cronograma cíclico é obrigatório para reagendamento.");
        }
        if (targetSessionId == null) {
            throw new DomainValidationException("targetSessionId", "Identificador da sessão alvo é obrigatório.");
        }
        if (strategy == null) {
            throw new DomainValidationException("strategy", "Estratégia de reagendamento é obrigatória.");
        }
        if (referenceDate == null) {
            throw new DomainValidationException("referenceDate", "Data de referência é obrigatória.");
        }
        if (now == null) {
            throw new DomainValidationException("now", "Timestamp atual (now) é obrigatório.");
        }

        List<ScheduledSession> sameScheduleSessions =
                (scheduleSessions == null ? List.<ScheduledSession>of() : scheduleSessions).stream()
                        .filter(Objects::nonNull)
                        .filter(s -> s.scheduleId().equals(schedule.id()))
                        .sorted(CHRONOLOGICAL_SESSION_ORDER)
                        .toList();

        ScheduledSession targetSession = sameScheduleSessions.stream()
                .filter(s -> s.id().equals(targetSessionId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Sessão agendada não encontrada no cronograma: " + targetSessionId
                ));

        if (targetSession.isTerminal()) {
            throw new HistoricalDataProtectedException(
                    "Sessão já encerrada (" + targetSession.status() + ") não pode ser marcada como não concluída novamente."
            );
        }

        Map<UUID, StudyTopic> topicById = (planTopics == null ? List.<StudyTopic>of() : planTopics).stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toMap(StudyTopic::id, Function.identity(), (a, b) -> a));

        StudyTopic targetTopic = topicById.get(targetSession.topicId());
        if (targetTopic == null) {
            throw new ResourceNotFoundException(
                    "Tópico da sessão não encontrado: " + targetSession.topicId()
            );
        }

        ScheduledSession closedSession = targetSession.markMissed(now);
        StudyExecutionLog immutableLogEntry = new StudyExecutionLog(
                UUID.randomUUID(),
                closedSession.planId(),
                closedSession.scheduleId(),
                closedSession.id(),
                targetTopic.id(),
                targetTopic.subject(),
                targetTopic.title(),
                targetTopic.block(),
                schedule.name(),
                ExecutionSource.SCHEDULED_SESSION,
                closedSession.plannedStartAt(),
                closedSession.plannedEndAt(),
                null,
                null,
                now,
                ExecutionOutcome.NAO_CONCLUIDO,
                0,
                0,
                strategy,
                targetTopic.status()
        );

        return switch (strategy) {
            case KEEP_AS_IS -> new RescheduleOutcome(
                    closedSession,
                    immutableLogEntry,
                    List.of(),
                    List.of()
            );
            case PUSH_QUEUE -> applyPushQueue(
                    schedule,
                    sameScheduleSessions,
                    targetSession,
                    closedSession,
                    targetTopic,
                    immutableLogEntry,
                    referenceDate,
                    now
            );
            case REABSORB_CIRCULAR -> applyReabsorbCircular(
                    schedule,
                    topicById,
                    sameScheduleSessions,
                    targetSession,
                    closedSession,
                    targetTopic,
                    immutableLogEntry,
                    referenceDate,
                    now
            );
        };
    }

    private RescheduleOutcome applyPushQueue(
            CyclicSchedule schedule,
            List<ScheduledSession> sameScheduleSessions,
            ScheduledSession targetSession,
            ScheduledSession closedSession,
            StudyTopic targetTopic,
            StudyExecutionLog immutableLogEntry,
            LocalDate referenceDate,
            OffsetDateTime now
    ) {
        boolean targetIsOverdue = targetSession.scheduledDate().isBefore(referenceDate);

        List<ScheduledSession> futurePendingToShift = sameScheduleSessions.stream()
                .filter(s -> !s.id().equals(targetSession.id()))
                .filter(s -> s.status() == SessionStatus.PENDENTE)
                .filter(s -> targetIsOverdue
                        ? !s.scheduledDate().isBefore(referenceDate)
                        : isStrictlyAfterSession(s, targetSession))
                .toList();

        Set<UUID> removedIds = futurePendingToShift.stream()
                .map(ScheduledSession::id)
                .collect(Collectors.toSet());

        Set<DateSlotKey> occupiedSlots = new HashSet<>();
        occupiedSlots.add(new DateSlotKey(closedSession.scheduledDate(), closedSession.slotIndex()));
        for (ScheduledSession s : sameScheduleSessions) {
            if (!s.id().equals(targetSession.id()) && !removedIds.contains(s.id())) {
                occupiedSlots.add(new DateSlotKey(s.scheduledDate(), s.slotIndex()));
            }
        }

        List<ScheduledSession> itemsToPlace = new ArrayList<>();
        if (targetTopic.isEligibleForCycleProjection()) {
            itemsToPlace.add(targetSession);
        }
        itemsToPlace.addAll(futurePendingToShift);

        if (itemsToPlace.isEmpty()) {
            return new RescheduleOutcome(closedSession, immutableLogEntry, List.of(), List.of());
        }

        LocalDate searchStart = targetIsOverdue ? referenceDate : targetSession.scheduledDate();
        LocalDate strictlyAfterDate = targetIsOverdue ? null : targetSession.scheduledDate();
        int strictlyAfterSlotIndex = targetIsOverdue ? -1 : targetSession.slotIndex();

        List<AvailableSlotTimeline.SlotOccurrence> freeSlots = collectNextFreeSlots(
                schedule,
                searchStart,
                referenceDate,
                strictlyAfterDate,
                strictlyAfterSlotIndex,
                occupiedSlots,
                itemsToPlace.size()
        );

        List<ScheduledSession> created = new ArrayList<>(itemsToPlace.size());
        for (int i = 0; i < itemsToPlace.size(); i++) {
            ScheduledSession source = itemsToPlace.get(i);
            AvailableSlotTimeline.SlotOccurrence slot = freeSlots.get(i);
            created.add(new ScheduledSession(
                    UUID.randomUUID(),
                    schedule.planId(),
                    schedule.id(),
                    source.topicId(),
                    slot.scheduledDate(),
                    slot.slotIndex(),
                    slot.plannedStartAt(),
                    slot.plannedEndAt(),
                    source.cycleRound(),
                    source.cyclePosition(),
                    source.isReabsorbed(),
                    source.reabsorbedOrder(),
                    SessionStatus.PENDENTE,
                    now,
                    now
            ));
        }

        List<UUID> sessionsToRemove = futurePendingToShift.stream()
                .map(ScheduledSession::id)
                .toList();

        return new RescheduleOutcome(closedSession, immutableLogEntry, sessionsToRemove, created);
    }

    private RescheduleOutcome applyReabsorbCircular(
            CyclicSchedule schedule,
            Map<UUID, StudyTopic> topicById,
            List<ScheduledSession> sameScheduleSessions,
            ScheduledSession targetSession,
            ScheduledSession closedSession,
            StudyTopic targetTopic,
            StudyExecutionLog immutableLogEntry,
            LocalDate referenceDate,
            OffsetDateTime now
    ) {
        if (!targetTopic.isEligibleForCycleProjection()) {
            return new RescheduleOutcome(closedSession, immutableLogEntry, List.of(), List.of());
        }

        int targetRound = targetSession.cycleRound();
        boolean targetIsOverdue = targetSession.scheduledDate().isBefore(referenceDate);

        int maxReabsorbedOrder = sameScheduleSessions.stream()
                .filter(s -> s.cycleRound() == targetRound && s.reabsorbedOrder() != null)
                .mapToInt(ScheduledSession::reabsorbedOrder)
                .max()
                .orElse(0);
        int nextReabsorbedOrder = maxReabsorbedOrder + 1;

        List<ScheduledSession> roundSessions = sameScheduleSessions.stream()
                .filter(s -> s.cycleRound() == targetRound)
                .toList();
        ScheduledSession lastInRound = roundSessions.getLast();

        // Case 1: Try to place in the first intermediate FREE slot strictly between targetSession (and >= referenceDate) and lastInRound
        LocalDate intermediateStart = targetIsOverdue ? referenceDate : targetSession.scheduledDate();
        if (!intermediateStart.isAfter(lastInRound.scheduledDate())) {
            Set<DateSlotKey> allExistingOccupied = new HashSet<>();
            for (ScheduledSession s : sameScheduleSessions) {
                allExistingOccupied.add(new DateSlotKey(s.scheduledDate(), s.slotIndex()));
            }

            List<AvailableSlotTimeline.SlotOccurrence> intermediateCandidates =
                    AvailableSlotTimeline.generate(schedule, intermediateStart, lastInRound.scheduledDate());

            for (AvailableSlotTimeline.SlotOccurrence slot : intermediateCandidates) {
                if (slot.scheduledDate().isBefore(referenceDate)) {
                    continue;
                }
                if (!targetIsOverdue && !isStrictlyAfterSlot(
                        slot.scheduledDate(), slot.slotIndex(),
                        targetSession.scheduledDate(), targetSession.slotIndex()
                )) {
                    continue;
                }
                if (!isStrictlyBeforeSlot(
                        slot.scheduledDate(), slot.slotIndex(),
                        lastInRound.scheduledDate(), lastInRound.slotIndex()
                )) {
                    continue;
                }
                if (allExistingOccupied.contains(new DateSlotKey(slot.scheduledDate(), slot.slotIndex()))) {
                    continue;
                }

                ScheduledSession reabsorbedSession = new ScheduledSession(
                        UUID.randomUUID(),
                        schedule.planId(),
                        schedule.id(),
                        targetSession.topicId(),
                        slot.scheduledDate(),
                        slot.slotIndex(),
                        slot.plannedStartAt(),
                        slot.plannedEndAt(),
                        targetRound,
                        targetSession.cyclePosition(),
                        true,
                        nextReabsorbedOrder,
                        SessionStatus.PENDENTE,
                        now,
                        now
                );
                return new RescheduleOutcome(
                        closedSession,
                        immutableLogEntry,
                        List.of(),
                        List.of(reabsorbedSession)
                );
            }
        }

        // Case 2: No intermediate free slot -> append to the END of targetRound preserving all current-round sessions,
        // and cleanly reproject ONLY future rounds (cycleRound > targetRound, PENDENTE, >= referenceDate).
        List<ScheduledSession> futureRoundPending = sameScheduleSessions.stream()
                .filter(s -> s.status() == SessionStatus.PENDENTE)
                .filter(s -> s.cycleRound() > targetRound)
                .filter(s -> !s.scheduledDate().isBefore(referenceDate))
                .toList();

        Set<UUID> removedIds = futureRoundPending.stream()
                .map(ScheduledSession::id)
                .collect(Collectors.toSet());

        Set<DateSlotKey> preservedOccupied = new HashSet<>();
        preservedOccupied.add(new DateSlotKey(closedSession.scheduledDate(), closedSession.slotIndex()));
        for (ScheduledSession s : sameScheduleSessions) {
            if (!s.id().equals(targetSession.id()) && !removedIds.contains(s.id())) {
                preservedOccupied.add(new DateSlotKey(s.scheduledDate(), s.slotIndex()));
            }
        }

        boolean lastInRoundBeforeRef = lastInRound.scheduledDate().isBefore(referenceDate);
        LocalDate reabsorbSearchStart = lastInRoundBeforeRef ? referenceDate : lastInRound.scheduledDate();
        LocalDate reabsorbAfterDate = lastInRoundBeforeRef ? null : lastInRound.scheduledDate();
        int reabsorbAfterSlotIndex = lastInRoundBeforeRef ? -1 : lastInRound.slotIndex();

        AvailableSlotTimeline.SlotOccurrence reabsorbSlot = collectNextFreeSlots(
                schedule,
                reabsorbSearchStart,
                referenceDate,
                reabsorbAfterDate,
                reabsorbAfterSlotIndex,
                preservedOccupied,
                1
        ).getFirst();

        ScheduledSession reabsorbedSession = new ScheduledSession(
                UUID.randomUUID(),
                schedule.planId(),
                schedule.id(),
                targetSession.topicId(),
                reabsorbSlot.scheduledDate(),
                reabsorbSlot.slotIndex(),
                reabsorbSlot.plannedStartAt(),
                reabsorbSlot.plannedEndAt(),
                targetRound,
                targetSession.cyclePosition(),
                true,
                nextReabsorbedOrder,
                SessionStatus.PENDENTE,
                now,
                now
        );

        preservedOccupied.add(new DateSlotKey(reabsorbSlot.scheduledDate(), reabsorbSlot.slotIndex()));

        List<ScheduledSession> created = new ArrayList<>();
        created.add(reabsorbedSession);

        if (!futureRoundPending.isEmpty()) {
            List<CycleSlot> eligibleSlots = schedule.cycleSlots().stream()
                    .sorted(Comparator.comparingInt(CycleSlot::slotOrder))
                    .filter(slot -> {
                        StudyTopic topic = topicById.get(slot.topicId());
                        return topic != null && topic.isEligibleForCycleProjection();
                    })
                    .toList();

            if (!eligibleSlots.isEmpty()) {
                int currentRound = targetRound + 1;
                int nextEligibleIndex = 0;

                ScheduledSession lastPreservedFutureRegular = null;
                for (ScheduledSession s : sameScheduleSessions) {
                    if (!s.id().equals(targetSession.id())
                            && !removedIds.contains(s.id())
                            && s.cycleRound() > targetRound
                            && !s.isReabsorbed()) {
                        lastPreservedFutureRegular = s;
                    }
                }
                if (lastPreservedFutureRegular != null) {
                    int lastPos = lastPreservedFutureRegular.cyclePosition();
                    int foundIndex = -1;
                    for (int i = 0; i < eligibleSlots.size(); i++) {
                        if (eligibleSlots.get(i).slotOrder() > lastPos) {
                            foundIndex = i;
                            break;
                        }
                    }
                    if (foundIndex >= 0) {
                        currentRound = lastPreservedFutureRegular.cycleRound();
                        nextEligibleIndex = foundIndex;
                    } else {
                        currentRound = lastPreservedFutureRegular.cycleRound() + 1;
                        nextEligibleIndex = 0;
                    }
                }

                List<AvailableSlotTimeline.SlotOccurrence> futureSlots = collectNextFreeSlots(
                        schedule,
                        reabsorbSlot.scheduledDate(),
                        referenceDate,
                        reabsorbSlot.scheduledDate(),
                        reabsorbSlot.slotIndex(),
                        preservedOccupied,
                        futureRoundPending.size()
                );

                for (AvailableSlotTimeline.SlotOccurrence slot : futureSlots) {
                    CycleSlot cycleSlot = eligibleSlots.get(nextEligibleIndex);
                    created.add(new ScheduledSession(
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
            }
        }

        List<UUID> sessionsToRemove = futureRoundPending.stream()
                .map(ScheduledSession::id)
                .toList();

        return new RescheduleOutcome(closedSession, immutableLogEntry, sessionsToRemove, created);
    }

    private List<AvailableSlotTimeline.SlotOccurrence> collectNextFreeSlots(
            CyclicSchedule schedule,
            LocalDate startDate,
            LocalDate minDate,
            LocalDate strictlyAfterDate,
            int strictlyAfterSlotIndex,
            Set<DateSlotKey> occupiedSlots,
            int requiredCount
    ) {
        if (requiredCount <= 0) {
            return List.of();
        }

        LocalDate cursor = startDate.isBefore(minDate) ? minDate : startDate;
        if (cursor.isBefore(schedule.startDate())) {
            cursor = schedule.startDate();
        }

        int maxSearchDays = Math.max(366, requiredCount * 14);
        int daysSearched = 0;
        List<AvailableSlotTimeline.SlotOccurrence> collected = new ArrayList<>(requiredCount);

        while (collected.size() < requiredCount && daysSearched <= maxSearchDays) {
            LocalDate chunkEnd = cursor.plusDays(27);
            List<AvailableSlotTimeline.SlotOccurrence> chunk =
                    AvailableSlotTimeline.generate(schedule, cursor, chunkEnd);

            for (AvailableSlotTimeline.SlotOccurrence slot : chunk) {
                if (slot.scheduledDate().isBefore(minDate)) {
                    continue;
                }
                if (strictlyAfterDate != null && !isStrictlyAfterSlot(
                        slot.scheduledDate(), slot.slotIndex(),
                        strictlyAfterDate, strictlyAfterSlotIndex
                )) {
                    continue;
                }
                if (occupiedSlots.contains(new DateSlotKey(slot.scheduledDate(), slot.slotIndex()))) {
                    continue;
                }
                collected.add(slot);
                if (collected.size() == requiredCount) {
                    break;
                }
            }

            cursor = chunkEnd.plusDays(1);
            daysSearched += 28;
        }

        if (collected.size() < requiredCount) {
            throw new DomainValidationException(
                    "schedule",
                    "Não há dias disponíveis suficientes no cronograma para reagendar as sessões."
            );
        }

        return List.copyOf(collected);
    }

    private static boolean isStrictlyAfterSession(ScheduledSession candidate, ScheduledSession reference) {
        if (candidate.scheduledDate().isAfter(reference.scheduledDate())) {
            return true;
        }
        if (candidate.scheduledDate().isBefore(reference.scheduledDate())) {
            return false;
        }
        if (candidate.slotIndex() != reference.slotIndex()) {
            return candidate.slotIndex() > reference.slotIndex();
        }
        return candidate.plannedStartAt().isAfter(reference.plannedStartAt());
    }

    private static boolean isStrictlyAfterSlot(
            LocalDate date,
            int slotIndex,
            LocalDate refDate,
            int refSlotIndex
    ) {
        if (date.isAfter(refDate)) {
            return true;
        }
        if (date.isBefore(refDate)) {
            return false;
        }
        return slotIndex > refSlotIndex;
    }

    private static boolean isStrictlyBeforeSlot(
            LocalDate date,
            int slotIndex,
            LocalDate refDate,
            int refSlotIndex
    ) {
        if (date.isBefore(refDate)) {
            return true;
        }
        if (date.isAfter(refDate)) {
            return false;
        }
        return slotIndex < refSlotIndex;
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

