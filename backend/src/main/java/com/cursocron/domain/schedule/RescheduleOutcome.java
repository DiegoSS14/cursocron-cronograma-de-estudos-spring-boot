package com.cursocron.domain.schedule;

import com.cursocron.domain.model.ScheduledSession;
import com.cursocron.domain.model.StudyExecutionLog;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record RescheduleOutcome(
        ScheduledSession closedSession,
        StudyExecutionLog immutableLogEntry,
        List<UUID> sessionsToRemove,
        List<ScheduledSession> sessionsToCreateOrUpdate,
        int unplacedCount,
        boolean noSlotAvailable,
        LocalDate updatedScheduleEndDate
) {

    public RescheduleOutcome(
            ScheduledSession closedSession,
            StudyExecutionLog immutableLogEntry,
            List<UUID> sessionsToRemove,
            List<ScheduledSession> sessionsToCreateOrUpdate
    ) {
        this(closedSession, immutableLogEntry, sessionsToRemove, sessionsToCreateOrUpdate, 0, false, null);
    }

    public RescheduleOutcome(
            ScheduledSession closedSession,
            StudyExecutionLog immutableLogEntry,
            List<UUID> sessionsToRemove,
            List<ScheduledSession> sessionsToCreateOrUpdate,
            int unplacedCount,
            boolean noSlotAvailable
    ) {
        this(closedSession, immutableLogEntry, sessionsToRemove, sessionsToCreateOrUpdate, unplacedCount, noSlotAvailable, null);
    }

    public RescheduleOutcome {
        Objects.requireNonNull(closedSession, "closedSession must not be null");
        Objects.requireNonNull(immutableLogEntry, "immutableLogEntry must not be null");
        sessionsToRemove = sessionsToRemove == null ? List.of() : List.copyOf(sessionsToRemove);
        sessionsToCreateOrUpdate = sessionsToCreateOrUpdate == null
                ? List.of()
                : List.copyOf(sessionsToCreateOrUpdate);
        if (unplacedCount < 0) {
            throw new IllegalArgumentException("unplacedCount must be >= 0");
        }
    }
}
