package com.cursocron.domain.schedule;

import com.cursocron.domain.model.ScheduledSession;
import com.cursocron.domain.model.StudyExecutionLog;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record RescheduleOutcome(
        ScheduledSession closedSession,
        StudyExecutionLog immutableLogEntry,
        List<UUID> sessionsToRemove,
        List<ScheduledSession> sessionsToCreateOrUpdate
) {
    public RescheduleOutcome {
        Objects.requireNonNull(closedSession, "closedSession must not be null");
        Objects.requireNonNull(immutableLogEntry, "immutableLogEntry must not be null");
        sessionsToRemove = sessionsToRemove == null ? List.of() : List.copyOf(sessionsToRemove);
        sessionsToCreateOrUpdate = sessionsToCreateOrUpdate == null
                ? List.of()
                : List.copyOf(sessionsToCreateOrUpdate);
    }
}

