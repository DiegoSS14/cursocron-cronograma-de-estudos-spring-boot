package com.cursocron.infrastructure.persistence.entity;

import com.cursocron.domain.model.ExecutionOutcome;
import com.cursocron.domain.model.ExecutionSource;
import com.cursocron.domain.model.ParetoBlock;
import com.cursocron.domain.model.RescheduleStrategy;
import com.cursocron.domain.model.TopicStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Immutable
@Table(name = "study_execution_logs")
public class StudyExecutionLogJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "plan_id", nullable = false, updatable = false)
    private UUID planId;

    @Column(name = "schedule_id", updatable = false)
    private UUID scheduleId;

    @Column(name = "scheduled_session_id", unique = true, updatable = false)
    private UUID scheduledSessionId;

    @Column(name = "topic_id", nullable = false, updatable = false)
    private UUID topicId;

    @Column(name = "topic_subject_snapshot", nullable = false, length = 120, updatable = false)
    private String topicSubjectSnapshot;

    @Column(name = "topic_title_snapshot", nullable = false, length = 240, updatable = false)
    private String topicTitleSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(name = "topic_block_snapshot", nullable = false, length = 20, updatable = false)
    private ParetoBlock topicBlockSnapshot;

    @Column(name = "schedule_name_snapshot", length = 120, updatable = false)
    private String scheduleNameSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(name = "execution_source", nullable = false, length = 24, updatable = false)
    private ExecutionSource executionSource;

    @Column(name = "planned_start_at", updatable = false)
    private OffsetDateTime plannedStartAt;

    @Column(name = "planned_end_at", updatable = false)
    private OffsetDateTime plannedEndAt;

    @Column(name = "actual_start_at", updatable = false)
    private OffsetDateTime actualStartAt;

    @Column(name = "actual_end_at", updatable = false)
    private OffsetDateTime actualEndAt;

    @Column(name = "recorded_at", nullable = false, updatable = false)
    private OffsetDateTime recordedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, length = 20, updatable = false)
    private ExecutionOutcome outcome;

    @Column(name = "questions_done", nullable = false, updatable = false)
    private int questionsDone;

    @Column(name = "questions_correct", nullable = false, updatable = false)
    private int questionsCorrect;

    @Enumerated(EnumType.STRING)
    @Column(name = "reschedule_strategy", length = 24, updatable = false)
    private RescheduleStrategy rescheduleStrategy;

    @Enumerated(EnumType.STRING)
    @Column(name = "resulting_topic_status", nullable = false, length = 20, updatable = false)
    private TopicStatus resultingTopicStatus;

    protected StudyExecutionLogJpaEntity() {
    }

    public StudyExecutionLogJpaEntity(
            UUID id,
            UUID planId,
            UUID scheduleId,
            UUID scheduledSessionId,
            UUID topicId,
            String topicSubjectSnapshot,
            String topicTitleSnapshot,
            ParetoBlock topicBlockSnapshot,
            String scheduleNameSnapshot,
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
        this.id = id;
        this.planId = planId;
        this.scheduleId = scheduleId;
        this.scheduledSessionId = scheduledSessionId;
        this.topicId = topicId;
        this.topicSubjectSnapshot = topicSubjectSnapshot;
        this.topicTitleSnapshot = topicTitleSnapshot;
        this.topicBlockSnapshot = topicBlockSnapshot;
        this.scheduleNameSnapshot = scheduleNameSnapshot;
        this.executionSource = executionSource;
        this.plannedStartAt = plannedStartAt;
        this.plannedEndAt = plannedEndAt;
        this.actualStartAt = actualStartAt;
        this.actualEndAt = actualEndAt;
        this.recordedAt = recordedAt;
        this.outcome = outcome;
        this.questionsDone = questionsDone;
        this.questionsCorrect = questionsCorrect;
        this.rescheduleStrategy = rescheduleStrategy;
        this.resultingTopicStatus = resultingTopicStatus;
    }

    public UUID getId() {
        return id;
    }

    public UUID getPlanId() {
        return planId;
    }

    public UUID getScheduleId() {
        return scheduleId;
    }

    public UUID getScheduledSessionId() {
        return scheduledSessionId;
    }

    public UUID getTopicId() {
        return topicId;
    }

    public String getTopicSubjectSnapshot() {
        return topicSubjectSnapshot;
    }

    public String getTopicTitleSnapshot() {
        return topicTitleSnapshot;
    }

    public ParetoBlock getTopicBlockSnapshot() {
        return topicBlockSnapshot;
    }

    public String getScheduleNameSnapshot() {
        return scheduleNameSnapshot;
    }

    public ExecutionSource getExecutionSource() {
        return executionSource;
    }

    public OffsetDateTime getPlannedStartAt() {
        return plannedStartAt;
    }

    public OffsetDateTime getPlannedEndAt() {
        return plannedEndAt;
    }

    public OffsetDateTime getActualStartAt() {
        return actualStartAt;
    }

    public OffsetDateTime getActualEndAt() {
        return actualEndAt;
    }

    public OffsetDateTime getRecordedAt() {
        return recordedAt;
    }

    public ExecutionOutcome getOutcome() {
        return outcome;
    }

    public int getQuestionsDone() {
        return questionsDone;
    }

    public int getQuestionsCorrect() {
        return questionsCorrect;
    }

    public RescheduleStrategy getRescheduleStrategy() {
        return rescheduleStrategy;
    }

    public TopicStatus getResultingTopicStatus() {
        return resultingTopicStatus;
    }
}

