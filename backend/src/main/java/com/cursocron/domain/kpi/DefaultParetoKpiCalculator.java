package com.cursocron.domain.kpi;

import com.cursocron.domain.exception.DomainValidationException;
import com.cursocron.domain.model.KpiScope;
import com.cursocron.domain.model.ParetoBlock;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

public class DefaultParetoKpiCalculator implements ParetoKpiCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal ZERO_ONE_DECIMAL = BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);

    @Override
    public ParetoKpiSnapshot calculate(
            UUID planId,
            KpiScope scope,
            List<TopicMetricsInput> topicMetrics
    ) {
        if (planId == null) {
            throw new IllegalArgumentException("planId é obrigatório para cálculo de KPIs.");
        }
        if (scope == null) {
            throw new IllegalArgumentException("KpiScope é obrigatório para cálculo de KPIs.");
        }

        List<TopicMetricsInput> safeMetrics = topicMetrics != null ? topicMetrics : List.of();

        long metaTotal = 0L;
        long realizadasTotal = 0L;
        long acertosTotal = 0L;
        long progressoLimitadoTotal = 0L;

        for (TopicMetricsInput item : safeMetrics) {
            if (item == null) {
                throw new DomainValidationException("topicMetrics", "Item de métrica de tópico não pode ser nulo.");
            }
            if (scope == KpiScope.PRINCIPAL && item.block() != ParetoBlock.PRINCIPAL) {
                continue;
            }
            if (item.archived() && item.questionsDone() == 0) {
                continue;
            }

            metaTotal += item.questionGoal();
            realizadasTotal += item.questionsDone();
            acertosTotal += item.questionsCorrect();
            progressoLimitadoTotal += Math.min(item.questionsDone(), item.questionGoal());
        }

        BigDecimal progressoGeralPercent = metaTotal == 0L
                ? ZERO_ONE_DECIMAL
                : BigDecimal.valueOf(progressoLimitadoTotal)
                        .multiply(HUNDRED)
                        .divide(BigDecimal.valueOf(metaTotal), 1, RoundingMode.HALF_UP);

        boolean hasAnsweredQuestions = realizadasTotal > 0L;
        BigDecimal mediaAcertosPercent = !hasAnsweredQuestions
                ? ZERO_ONE_DECIMAL
                : BigDecimal.valueOf(acertosTotal)
                        .multiply(HUNDRED)
                        .divide(BigDecimal.valueOf(realizadasTotal), 1, RoundingMode.HALF_UP);

        return new ParetoKpiSnapshot(
                planId,
                scope,
                Math.toIntExact(metaTotal),
                Math.toIntExact(realizadasTotal),
                progressoGeralPercent,
                mediaAcertosPercent,
                hasAnsweredQuestions
        );
    }

    @Override
    public BigDecimal calculateTopicAccuracy(int questionsDone, int questionsCorrect) {
        if (questionsDone < 0) {
            throw new DomainValidationException("questionsDone", "Questões realizadas não pode ser negativo.");
        }
        if (questionsCorrect < 0) {
            throw new DomainValidationException("questionsCorrect", "Questões corretas não pode ser negativo.");
        }
        if (questionsCorrect > questionsDone) {
            throw new DomainValidationException(
                    "questionsCorrect",
                    "Quantidade de acertos não pode exceder a quantidade de questões realizadas."
            );
        }
        if (questionsDone == 0) {
            return ZERO_ONE_DECIMAL;
        }
        return BigDecimal.valueOf(questionsCorrect)
                .multiply(HUNDRED)
                .divide(BigDecimal.valueOf(questionsDone), 1, RoundingMode.HALF_UP);
    }
}

