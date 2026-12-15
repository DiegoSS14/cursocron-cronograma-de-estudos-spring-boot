package com.cursocron.infrastructure.persistence.mapper;

import com.cursocron.domain.model.StudyExecutionLog;
import com.cursocron.infrastructure.persistence.entity.StudyExecutionLogJpaEntity;
import org.springframework.stereotype.Component;

@Component
public class StudyExecutionLogPersistenceMapper {

    public StudyExecutionLogJpaEntity toEntity(StudyExecutionLog domain) {
        return new StudyExecutionLogJpaEntity(
                domain.id(),
                domain.planId(),
                domain.scheduleId(),
                domain.scheduledSessionId(),
                domain.topicId(),
                domain.topicSubjectSnapshot(),
                domain.topicTitleSnapshot(),
                domain.topicBlockSnapshot(),
                domain.scheduleNameSnapshot(),
                domain.executionSource(),
                domain.plannedStartAt(),
                domain.plannedEndAt(),
                domain.actualStartAt(),
                domain.actualEndAt(),
                domain.recordedAt(),
                domain.outcome(),
                domain.questionsDone(),
                domain.questionsCorrect(),
                domain.rescheduleStrategy(),
                domain.resultingTopicStatus()
        );
    }

    public StudyExecutionLog toDomain(StudyExecutionLogJpaEntity entity) {
        return new StudyExecutionLog(
                entity.getId(),
                entity.getPlanId(),
                entity.getScheduleId(),
                entity.getScheduledSessionId(),
                entity.getTopicId(),
                entity.getTopicSubjectSnapshot(),
                entity.getTopicTitleSnapshot(),
                entity.getTopicBlockSnapshot(),
                entity.getScheduleNameSnapshot(),
                entity.getExecutionSource(),
                entity.getPlannedStartAt(),
                entity.getPlannedEndAt(),
                entity.getActualStartAt(),
                entity.getActualEndAt(),
                entity.getRecordedAt(),
                entity.getOutcome(),
                entity.getQuestionsDone(),
                entity.getQuestionsCorrect(),
                entity.getRescheduleStrategy(),
                entity.getResultingTopicStatus()
        );
    }
}

