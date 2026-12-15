package com.cursocron.application.usecase;

import com.cursocron.application.port.CyclicScheduleRepositoryPort;
import com.cursocron.application.port.ScheduledSessionRepositoryPort;
import com.cursocron.application.port.StudyExecutionLogRepositoryPort;
import com.cursocron.application.port.StudyExecutionLogRepositoryPort.TopicQuestionAggregate;
import com.cursocron.application.port.StudyTopicRepositoryPort;
import com.cursocron.application.usecase.StudyPlanManagementService.TopicWithMetricsView;
import com.cursocron.domain.exception.DomainValidationException;
import com.cursocron.domain.exception.HistoricalDataProtectedException;
import com.cursocron.domain.exception.ResourceNotFoundException;
import com.cursocron.domain.kpi.ParetoKpiSnapshot;
import com.cursocron.domain.model.CyclicSchedule;
import com.cursocron.domain.model.ExecutionOutcome;
import com.cursocron.domain.model.ExecutionSource;
import com.cursocron.domain.model.KpiScope;
import com.cursocron.domain.model.ScheduledSession;
import com.cursocron.domain.model.StudyExecutionLog;
import com.cursocron.domain.model.StudyTopic;
import com.cursocron.domain.model.TopicStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

@Service
public class SessionExecutionService {

    public record CompleteSessionCommand(
            OffsetDateTime actualStartAt,
            OffsetDateTime actualEndAt,
            int questionsDone,
            int questionsCorrect,
            TopicStatus resultingTopicStatus
    ) {}

    public record CheckInResultView(
            StudyExecutionLog executionLog,
            TopicWithMetricsView updatedTopic,
            ParetoKpiSnapshot principalKpis,
            ParetoKpiSnapshot consolidatedKpis
    ) {}

    private final ScheduledSessionRepositoryPort sessionRepository;
    private final CyclicScheduleRepositoryPort scheduleRepository;
    private final StudyTopicRepositoryPort topicRepository;
    private final StudyExecutionLogRepositoryPort executionLogRepository;
    private final PlanKpiQueryService planKpiQueryService;
    private final CyclicScheduleManagementService scheduleManagementService;
    private final Clock clock;

    public SessionExecutionService(
            ScheduledSessionRepositoryPort sessionRepository,
            CyclicScheduleRepositoryPort scheduleRepository,
            StudyTopicRepositoryPort topicRepository,
            StudyExecutionLogRepositoryPort executionLogRepository,
            PlanKpiQueryService planKpiQueryService,
            CyclicScheduleManagementService scheduleManagementService,
            Clock clock
    ) {
        this.sessionRepository = sessionRepository;
        this.scheduleRepository = scheduleRepository;
        this.topicRepository = topicRepository;
        this.executionLogRepository = executionLogRepository;
        this.planKpiQueryService = planKpiQueryService;
        this.scheduleManagementService = scheduleManagementService;
        this.clock = clock;
    }

    @Transactional
    public CheckInResultView completeSession(UUID sessionId, CompleteSessionCommand cmd) {
        if (cmd == null) {
            throw new DomainValidationException("request", "Dados do check-in são obrigatórios.");
        }

        ScheduledSession existingSession = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Sessão agendada não encontrada: " + sessionId));

        if (existingSession.isTerminal() || executionLogRepository.existsByScheduledSessionId(sessionId)) {
            throw new HistoricalDataProtectedException(
                    "Sessão já encerrada (" + existingSession.status() + ") não pode ser concluída novamente."
            );
        }

        validateCompleteCommand(cmd);

        StudyTopic existingTopic = topicRepository.findById(existingSession.topicId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Tópico da sessão não encontrado: " + existingSession.topicId()
                ));

        CyclicSchedule schedule = scheduleRepository.findById(existingSession.scheduleId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Cronograma cíclico da sessão não encontrado: " + existingSession.scheduleId()
                ));

        OffsetDateTime now = OffsetDateTime.now(clock);

        // 1. Mark session as CONCLUIDO (terminal immutable state)
        ScheduledSession completedSession = existingSession.markCompleted(now);
        sessionRepository.save(completedSession);

        // 2. Append immutable execution log with topic & schedule snapshots
        StudyExecutionLog executionLog = new StudyExecutionLog(
                UUID.randomUUID(),
                completedSession.planId(),
                completedSession.scheduleId(),
                completedSession.id(),
                existingTopic.id(),
                existingTopic.subject(),
                existingTopic.title(),
                existingTopic.block(),
                schedule.name(),
                ExecutionSource.SCHEDULED_SESSION,
                completedSession.plannedStartAt(),
                completedSession.plannedEndAt(),
                cmd.actualStartAt(),
                cmd.actualEndAt(),
                now,
                ExecutionOutcome.CONCLUIDO,
                cmd.questionsDone(),
                cmd.questionsCorrect(),
                null,
                cmd.resultingTopicStatus()
        );
        StudyExecutionLog savedLog = executionLogRepository.append(executionLog);

        // 3. Update topic status (including NAO_INICIADO -> EM_ANDAMENTO or -> DOMINADO)
        boolean wasEligible = existingTopic.isEligibleForCycleProjection();
        StudyTopic updatedTopic = existingTopic.status() != cmd.resultingTopicStatus()
                ? topicRepository.save(existingTopic.withStatus(cmd.resultingTopicStatus(), now))
                : existingTopic;

        // 4. Reproject active schedules if topic eligibility changed (e.g. became DOMINADO -> FR-008)
        if (wasEligible != updatedTopic.isEligibleForCycleProjection()) {
            scheduleManagementService.reprojectActiveSchedulesForTopic(
                    updatedTopic.planId(),
                    updatedTopic.id()
            );
        }

        // 5. Derive updated topic metrics & deterministic KPIs (PRINCIPAL + CONSOLIDADO)
        TopicQuestionAggregate topicAggregate = executionLogRepository.aggregateByTopicId(updatedTopic.id());
        int topicDone = topicAggregate.questionsDone();
        int topicCorrect = topicAggregate.questionsCorrect();
        TopicWithMetricsView updatedTopicView = new TopicWithMetricsView(
                updatedTopic,
                topicDone,
                topicCorrect,
                planKpiQueryService.calculateTopicAccuracy(topicDone, topicCorrect),
                topicDone > 0,
                topicAggregate.hasExecutionHistory()
        );

        ParetoKpiSnapshot principalKpis =
                planKpiQueryService.calculatePlanKpis(completedSession.planId(), KpiScope.PRINCIPAL);
        ParetoKpiSnapshot consolidatedKpis =
                planKpiQueryService.calculatePlanKpis(completedSession.planId(), KpiScope.CONSOLIDADO);

        return new CheckInResultView(savedLog, updatedTopicView, principalKpis, consolidatedKpis);
    }

    private void validateCompleteCommand(CompleteSessionCommand cmd) {
        if (cmd.actualStartAt() == null) {
            throw new DomainValidationException(
                    "actualStartAt",
                    "Data/hora efetiva de início é obrigatória."
            );
        }
        if (cmd.actualEndAt() == null) {
            throw new DomainValidationException(
                    "actualEndAt",
                    "Data/hora efetiva de fim é obrigatória."
            );
        }
        if (!cmd.actualEndAt().isAfter(cmd.actualStartAt())) {
            throw new DomainValidationException(
                    "actualEndAt",
                    "Data/hora efetiva de fim deve ser posterior à data/hora efetiva de início."
            );
        }
        if (cmd.questionsDone() < 0) {
            throw new DomainValidationException(
                    "questionsDone",
                    "Questões realizadas deve ser maior ou igual a zero."
            );
        }
        if (cmd.questionsCorrect() < 0) {
            throw new DomainValidationException(
                    "questionsCorrect",
                    "Quantidade de acertos deve ser maior ou igual a zero."
            );
        }
        if (cmd.questionsCorrect() > cmd.questionsDone()) {
            throw new DomainValidationException(
                    "questionsCorrect",
                    "Quantidade de acertos não pode exceder questões realizadas."
            );
        }
        if (cmd.resultingTopicStatus() == null
                || (cmd.resultingTopicStatus() != TopicStatus.EM_ANDAMENTO
                && cmd.resultingTopicStatus() != TopicStatus.DOMINADO)) {
            throw new DomainValidationException(
                    "resultingTopicStatus",
                    "Status resultante do tópico no check-in concluído deve ser EM_ANDAMENTO ou DOMINADO."
            );
        }
    }
}

