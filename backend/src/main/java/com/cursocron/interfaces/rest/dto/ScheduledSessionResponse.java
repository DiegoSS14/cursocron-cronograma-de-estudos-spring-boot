package com.cursocron.interfaces.rest.dto;

import com.cursocron.application.usecase.CyclicScheduleManagementService.ScheduledSessionView;
import com.cursocron.domain.model.ParetoBlock;
import com.cursocron.domain.model.ScheduledSession;
import com.cursocron.domain.model.SessionStatus;
import com.cursocron.domain.model.StudyTopic;
import com.cursocron.domain.model.TopicPriority;
import com.cursocron.domain.model.TopicStatus;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record ScheduledSessionResponse(
        UUID id,
        UUID planId,
        UUID scheduleId,
        String scheduleName,
        UUID topicId,
        String subject,
        String topicTitle,
        ParetoBlock block,
        TopicPriority priority,
        String recommendedAction,
        TopicStatus topicStatus,
        int questionGoal,
        int topicQuestionsDone,
        int topicQuestionsCorrect,
        double topicAccuracyPercent,
        LocalDate scheduledDate,
        OffsetDateTime plannedStartAt,
        OffsetDateTime plannedEndAt,
        int cycleRound,
        boolean isReabsorbed,
        SessionStatus status,
        boolean hasTimeConflict,
        List<UUID> conflictingSessionIds,
        List<ExecutionLogResponse> recentExecutions
) {
    public static ScheduledSessionResponse from(ScheduledSessionView view) {
        ScheduledSession s = view.session();
        StudyTopic t = view.topic();
        List<ExecutionLogResponse> recent = view.recentExecutions() == null
                ? List.of()
                : view.recentExecutions().stream()
                        .map(ExecutionLogResponse::from)
                        .toList();
        return new ScheduledSessionResponse(
                s.id(),
                s.planId(),
                s.scheduleId(),
                view.scheduleName(),
                s.topicId(),
                t.subject(),
                t.title(),
                t.block(),
                t.priority(),
                t.recommendedAction(),
                t.status(),
                t.questionGoal(),
                view.topicQuestionsDone(),
                view.topicQuestionsCorrect(),
                view.topicAccuracyPercent().doubleValue(),
                s.scheduledDate(),
                s.plannedStartAt(),
                s.plannedEndAt(),
                s.cycleRound(),
                s.isReabsorbed(),
                s.status(),
                view.hasTimeConflict(),
                view.conflictingSessionIds(),
                recent
        );
    }
}
