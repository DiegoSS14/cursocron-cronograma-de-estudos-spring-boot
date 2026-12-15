package com.cursocron.infrastructure.persistence.mapper;

import com.cursocron.domain.model.ScheduledSession;
import com.cursocron.infrastructure.persistence.entity.ScheduledSessionJpaEntity;
import org.springframework.stereotype.Component;

@Component
public class ScheduledSessionPersistenceMapper {

    public ScheduledSessionJpaEntity toEntity(ScheduledSession session) {
        return new ScheduledSessionJpaEntity(
                session.id(),
                session.planId(),
                session.scheduleId(),
                session.topicId(),
                session.scheduledDate(),
                session.slotIndex(),
                session.plannedStartAt(),
                session.plannedEndAt(),
                session.cycleRound(),
                session.cyclePosition(),
                session.isReabsorbed(),
                session.reabsorbedOrder(),
                session.status(),
                session.createdAt(),
                session.updatedAt()
        );
    }

    public ScheduledSession toDomain(ScheduledSessionJpaEntity entity) {
        return new ScheduledSession(
                entity.getId(),
                entity.getPlanId(),
                entity.getScheduleId(),
                entity.getTopicId(),
                entity.getScheduledDate(),
                entity.getSlotIndex(),
                entity.getPlannedStartAt(),
                entity.getPlannedEndAt(),
                entity.getCycleRound(),
                entity.getCyclePosition(),
                entity.isReabsorbed(),
                entity.getReabsorbedOrder(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}

