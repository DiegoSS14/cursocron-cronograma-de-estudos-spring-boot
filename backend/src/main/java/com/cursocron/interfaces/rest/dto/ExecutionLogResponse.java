package com.cursocron.interfaces.rest.dto;

import com.cursocron.domain.model.ExecutionOutcome;
import com.cursocron.domain.model.ExecutionSource;
import com.cursocron.domain.model.ParetoBlock;
import com.cursocron.domain.model.RescheduleStrategy;
import com.cursocron.domain.model.StudyExecutionLog;
import com.cursocron.domain.model.TopicStatus;

import java.time.OffsetDateTime;
import java.util.UUID;

public record ExecutionLogResponse(
        UUID id,
        UUID planId,
        UUID scheduleId,
        String scheduleName,
        UUID scheduledSessionId,
        UUID topicId,
        String topicSubject,
        String topicTitle,
        ParetoBlock topicBlock,
        ExecutionSource executionSource,
        OffsetDateTime plannedStartAt,
        OffsetDateTime plannedEndAt,
        OffsetDateTime actualStartAt,
        OffsetDateTime actualEndAt,
        OffsetDateTime recordedAt,
        ExecutionOutcome outcome,
        int questionsDone,
        int questionsCorrect,
        RescheduleStrategy rescheduleStrategy,
        TopicStatus resultingTopicStatus
) {
    public static ExecutionLogResponse from(StudyExecutionLog log) {
        return new ExecutionLogResponse(
                log.id(),
                log.planId(),
                log.scheduleId(),
                log.scheduleNameSnapshot(),
                log.scheduledSessionId(),
                log.topicId(),
                log.topicSubjectSnapshot(),
                log.topicTitleSnapshot(),
                log.topicBlockSnapshot(),
                log.executionSource(),
                log.plannedStartAt(),
                log.plannedEndAt(),
                log.actualStartAt(),
                log.actualEndAt(),
                log.recordedAt(),
                log.outcome(),
                log.questionsDone(),
                log.questionsCorrect(),
                log.rescheduleStrategy(),
                log.resultingTopicStatus()
        );
    }
}

