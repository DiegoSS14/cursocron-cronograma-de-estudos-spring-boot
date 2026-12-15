package com.cursocron.application.usecase;

import com.cursocron.application.port.StudyExecutionLogRepositoryPort;
import com.cursocron.application.port.StudyExecutionLogRepositoryPort.TopicQuestionAggregate;
import com.cursocron.application.port.StudyPlanRepositoryPort;
import com.cursocron.application.port.StudyTopicRepositoryPort;
import com.cursocron.domain.exception.ResourceNotFoundException;
import com.cursocron.domain.kpi.ParetoKpiCalculator;
import com.cursocron.domain.kpi.ParetoKpiSnapshot;
import com.cursocron.domain.kpi.TopicMetricsInput;
import com.cursocron.domain.model.KpiScope;
import com.cursocron.domain.model.StudyTopic;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PlanKpiQueryService {

    private final StudyPlanRepositoryPort planRepository;
    private final StudyTopicRepositoryPort topicRepository;
    private final StudyExecutionLogRepositoryPort executionLogRepository;
    private final ParetoKpiCalculator kpiCalculator;

    public PlanKpiQueryService(
            StudyPlanRepositoryPort planRepository,
            StudyTopicRepositoryPort topicRepository,
            StudyExecutionLogRepositoryPort executionLogRepository,
            ParetoKpiCalculator kpiCalculator
    ) {
        this.planRepository = planRepository;
        this.topicRepository = topicRepository;
        this.executionLogRepository = executionLogRepository;
        this.kpiCalculator = kpiCalculator;
    }

    @Transactional(readOnly = true)
    public ParetoKpiSnapshot calculatePlanKpis(UUID planId, KpiScope scope) {
        if (!planRepository.existsById(planId)) {
            throw new ResourceNotFoundException("Plano de estudos não encontrado: " + planId);
        }
        KpiScope effectiveScope = scope != null ? scope : KpiScope.PRINCIPAL;
        List<StudyTopic> topics = topicRepository.findByPlanId(planId);
        Map<UUID, TopicQuestionAggregate> aggregates = executionLogRepository.aggregateByPlanId(planId);
        return calculateForLoadedData(planId, effectiveScope, topics, aggregates);
    }

    public ParetoKpiSnapshot calculateForLoadedData(
            UUID planId,
            KpiScope scope,
            List<StudyTopic> topics,
            Map<UUID, TopicQuestionAggregate> aggregates
    ) {
        KpiScope effectiveScope = scope != null ? scope : KpiScope.PRINCIPAL;
        List<TopicMetricsInput> inputs = new ArrayList<>(topics.size());
        for (StudyTopic topic : topics) {
            TopicQuestionAggregate aggregate = aggregates.getOrDefault(
                    topic.id(),
                    TopicQuestionAggregate.empty(topic.id())
            );
            inputs.add(new TopicMetricsInput(
                    topic.id(),
                    topic.block(),
                    topic.questionGoal(),
                    topic.archived(),
                    aggregate.questionsDone(),
                    aggregate.questionsCorrect()
            ));
        }
        return kpiCalculator.calculate(planId, effectiveScope, inputs);
    }

    public BigDecimal calculateTopicAccuracy(int questionsDone, int questionsCorrect) {
        return kpiCalculator.calculateTopicAccuracy(questionsDone, questionsCorrect);
    }
}

