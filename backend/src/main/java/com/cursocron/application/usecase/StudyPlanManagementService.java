package com.cursocron.application.usecase;

import com.cursocron.application.port.StudyPlanRepositoryPort;
import com.cursocron.application.port.StudyTopicRepositoryPort;
import com.cursocron.application.port.StudyTopicRepositoryPort.TopicExecutionSummary;
import com.cursocron.domain.exception.HistoricalDataProtectedException;
import com.cursocron.domain.exception.ResourceNotFoundException;
import com.cursocron.domain.model.KpiScope;
import com.cursocron.domain.model.ParetoBlock;
import com.cursocron.domain.model.PlanStatus;
import com.cursocron.domain.model.StudyPlan;
import com.cursocron.domain.model.StudyTopic;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class StudyPlanManagementService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal ZERO_ONE_DECIMAL = BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);

    private static final Comparator<StudyTopic> PARETO_TOPIC_COMPARATOR = Comparator
            .comparingInt(StudyTopic::displayOrder)
            .thenComparingInt(t -> t.priority().sortWeight())
            .thenComparing(StudyTopic::createdAt);

    public record PlanSummaryView(
            StudyPlan plan,
            int principalTopicsCount,
            int lowRiskTopicsCount
    ) {}

    public record TopicWithMetricsView(
            StudyTopic topic,
            int questionsDone,
            int questionsCorrect,
            BigDecimal accuracyPercent,
            boolean hasAnsweredQuestions,
            boolean hasExecutionHistory
    ) {}

    public record PlanKpisView(
            UUID planId,
            KpiScope scope,
            int metaTotalQuestoes,
            int questoesRealizadas,
            BigDecimal progressoGeralPercent,
            BigDecimal mediaAcertosPercent,
            boolean hasAnsweredQuestions
    ) {}

    public record PlanDetailView(
            StudyPlan plan,
            PlanKpisView kpis,
            List<TopicWithMetricsView> principalTopics,
            List<TopicWithMetricsView> lowRiskTopics
    ) {}

    private final StudyPlanRepositoryPort planRepository;
    private final StudyTopicRepositoryPort topicRepository;
    private final Clock clock;

    public StudyPlanManagementService(
            StudyPlanRepositoryPort planRepository,
            StudyTopicRepositoryPort topicRepository,
            Clock clock
    ) {
        this.planRepository = planRepository;
        this.topicRepository = topicRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<PlanSummaryView> listPlans(PlanStatus statusFilter) {
        List<StudyPlan> plans = statusFilter == null
                ? planRepository.findAllOrderByCreatedAtDesc()
                : planRepository.findByStatusOrderByCreatedAtDesc(statusFilter);

        return plans.stream()
                .map(this::toSummaryView)
                .toList();
    }

    @Transactional(readOnly = true)
    public PlanDetailView getPlanDetail(UUID planId, KpiScope scope, boolean includeArchivedTopics) {
        StudyPlan plan = planRepository.findById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("Plano de estudos não encontrado: " + planId));

        KpiScope effectiveScope = scope != null ? scope : KpiScope.PRINCIPAL;
        List<StudyTopic> allTopics = topicRepository.findByPlanId(planId);
        Map<UUID, TopicExecutionSummary> summaries = topicRepository.findExecutionSummariesByPlanId(planId);

        PlanKpisView kpis = computeKpis(planId, effectiveScope, allTopics, summaries);

        List<TopicWithMetricsView> principalTopics = allTopics.stream()
                .filter(t -> t.block() == ParetoBlock.PRINCIPAL)
                .filter(t -> includeArchivedTopics || !t.archived())
                .sorted(PARETO_TOPIC_COMPARATOR)
                .map(t -> toTopicWithMetrics(t, summaries.getOrDefault(t.id(), TopicExecutionSummary.empty(t.id()))))
                .toList();

        List<TopicWithMetricsView> lowRiskTopics = allTopics.stream()
                .filter(t -> t.block() == ParetoBlock.BAIXO_RISCO)
                .filter(t -> includeArchivedTopics || !t.archived())
                .sorted(PARETO_TOPIC_COMPARATOR)
                .map(t -> toTopicWithMetrics(t, summaries.getOrDefault(t.id(), TopicExecutionSummary.empty(t.id()))))
                .toList();

        return new PlanDetailView(plan, kpis, principalTopics, lowRiskTopics);
    }

    @Transactional
    public PlanSummaryView updatePlanMetadata(UUID planId, String title, String targetExam) {
        StudyPlan existing = planRepository.findById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("Plano de estudos não encontrado: " + planId));

        StudyPlan updated = existing.withMetadata(title, targetExam, OffsetDateTime.now(clock));
        StudyPlan saved = planRepository.save(updated);
        return toSummaryView(saved);
    }

    @Transactional
    public PlanSummaryView updatePlanStatus(UUID planId, PlanStatus status) {
        StudyPlan existing = planRepository.findById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("Plano de estudos não encontrado: " + planId));

        StudyPlan updated = existing.withStatus(status, OffsetDateTime.now(clock));
        StudyPlan saved = planRepository.save(updated);
        return toSummaryView(saved);
    }

    @Transactional
    public void deletePlan(UUID planId) {
        if (!planRepository.existsById(planId)) {
            throw new ResourceNotFoundException("Plano de estudos não encontrado: " + planId);
        }
        if (planRepository.hasExecutionHistory(planId)) {
            throw new HistoricalDataProtectedException(
                    "Não é possível excluir este plano porque já existem registros históricos de estudo vinculados. Utilize o arquivamento do plano para preservar o histórico."
            );
        }
        planRepository.deleteById(planId);
    }

    private PlanSummaryView toSummaryView(StudyPlan plan) {
        List<StudyTopic> topics = topicRepository.findByPlanId(plan.id());
        int principalCount = (int) topics.stream()
                .filter(t -> !t.archived() && t.block() == ParetoBlock.PRINCIPAL)
                .count();
        int lowRiskCount = (int) topics.stream()
                .filter(t -> !t.archived() && t.block() == ParetoBlock.BAIXO_RISCO)
                .count();
        return new PlanSummaryView(plan, principalCount, lowRiskCount);
    }

    public static TopicWithMetricsView toTopicWithMetrics(StudyTopic topic, TopicExecutionSummary summary) {
        int done = summary.questionsDone();
        int correct = summary.questionsCorrect();
        boolean hasAnswered = done > 0;
        BigDecimal accuracy = hasAnswered
                ? BigDecimal.valueOf(correct)
                        .multiply(HUNDRED)
                        .divide(BigDecimal.valueOf(done), 1, RoundingMode.HALF_UP)
                : ZERO_ONE_DECIMAL;

        return new TopicWithMetricsView(
                topic,
                done,
                correct,
                accuracy,
                hasAnswered,
                summary.hasExecutionHistory()
        );
    }

    private PlanKpisView computeKpis(
            UUID planId,
            KpiScope scope,
            List<StudyTopic> allTopics,
            Map<UUID, TopicExecutionSummary> summaries
    ) {
        int metaTotal = 0;
        int realizadasTotal = 0;
        int acertosTotal = 0;
        int progressoLimitadoTotal = 0;

        for (StudyTopic topic : allTopics) {
            if (scope == KpiScope.PRINCIPAL && topic.block() != ParetoBlock.PRINCIPAL) {
                continue;
            }
            TopicExecutionSummary summary = summaries.getOrDefault(topic.id(), TopicExecutionSummary.empty(topic.id()));
            boolean hasCompletedHistory = summary.questionsDone() > 0 || summary.hasExecutionHistory();
            if (topic.archived() && !hasCompletedHistory) {
                continue;
            }

            int goal = topic.questionGoal();
            int done = summary.questionsDone();
            int correct = summary.questionsCorrect();

            metaTotal += goal;
            realizadasTotal += done;
            acertosTotal += correct;
            progressoLimitadoTotal += Math.min(done, goal);
        }

        BigDecimal progressoGeral = metaTotal == 0
                ? ZERO_ONE_DECIMAL
                : BigDecimal.valueOf(progressoLimitadoTotal)
                        .multiply(HUNDRED)
                        .divide(BigDecimal.valueOf(metaTotal), 1, RoundingMode.HALF_UP);

        boolean hasAnsweredQuestions = realizadasTotal > 0;
        BigDecimal mediaAcertos = !hasAnsweredQuestions
                ? ZERO_ONE_DECIMAL
                : BigDecimal.valueOf(acertosTotal)
                        .multiply(HUNDRED)
                        .divide(BigDecimal.valueOf(realizadasTotal), 1, RoundingMode.HALF_UP);

        return new PlanKpisView(
                planId,
                scope,
                metaTotal,
                realizadasTotal,
                progressoGeral,
                mediaAcertos,
                hasAnsweredQuestions
        );
    }
}

