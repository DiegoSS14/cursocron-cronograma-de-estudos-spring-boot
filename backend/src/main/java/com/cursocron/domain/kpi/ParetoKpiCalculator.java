package com.cursocron.domain.kpi;

import com.cursocron.domain.model.KpiScope;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface ParetoKpiCalculator {

    ParetoKpiSnapshot calculate(
            UUID planId,
            KpiScope scope,
            List<TopicMetricsInput> topicMetrics
    );

    BigDecimal calculateTopicAccuracy(int questionsDone, int questionsCorrect);
}

