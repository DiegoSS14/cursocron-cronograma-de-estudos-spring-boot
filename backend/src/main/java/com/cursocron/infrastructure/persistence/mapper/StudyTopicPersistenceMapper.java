package com.cursocron.infrastructure.persistence.mapper;

import com.cursocron.domain.model.StudyTopic;
import com.cursocron.infrastructure.persistence.entity.StudyTopicJpaEntity;
import org.springframework.stereotype.Component;

@Component
public class StudyTopicPersistenceMapper {

    public StudyTopicJpaEntity toEntity(StudyTopic topic) {
        return new StudyTopicJpaEntity(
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
                topic.createdAt(),
                topic.updatedAt()
        );
    }

    public StudyTopic toDomain(StudyTopicJpaEntity entity) {
        return new StudyTopic(
                entity.getId(),
                entity.getPlanId(),
                entity.getBlock(),
                entity.getSubject(),
                entity.getTitle(),
                entity.getPriority(),
                entity.getDisplayOrder(),
                entity.getRecommendedAction(),
                entity.getQuestionGoal(),
                entity.getStatus(),
                entity.isArchived(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}

