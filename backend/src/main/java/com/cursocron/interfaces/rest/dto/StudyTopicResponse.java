package com.cursocron.interfaces.rest.dto;

import com.cursocron.application.usecase.StudyPlanManagementService.TopicWithMetricsView;
import com.cursocron.domain.model.ParetoBlock;
import com.cursocron.domain.model.StudyTopic;
import com.cursocron.domain.model.TopicPriority;
import com.cursocron.domain.model.TopicStatus;

import java.util.UUID;

public record StudyTopicResponse(
        UUID id,
        UUID planId,
        ParetoBlock block,
        String subject,
        String title,
        TopicPriority priority,
        int displayOrder,
        String recommendedAction,
        int questionGoal,
        TopicStatus status,
        boolean archived,
        int questionsDone,
        int questionsCorrect,
        double accuracyPercent,
        boolean hasAnsweredQuestions,
        boolean hasExecutionHistory
) {
    public static StudyTopicResponse from(TopicWithMetricsView view) {
        StudyTopic topic = view.topic();
        return new StudyTopicResponse(
                topic.id(),
                topic.planId(),
                topic.block(),
                topic.subject(),
                topic.title(),
                topic.priority(),
                topic.displayOrder(),
                topic.recommendedAction(),
                topic.questionGoal(),
                topic.status(),
                topic.archived(),
                view.questionsDone(),
                view.questionsCorrect(),
                view.accuracyPercent().doubleValue(),
                view.hasAnsweredQuestions(),
                view.hasExecutionHistory()
        );
    }
}

