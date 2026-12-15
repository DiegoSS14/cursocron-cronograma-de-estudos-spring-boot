package com.cursocron.domain.kpi;

import com.cursocron.domain.exception.DomainValidationException;
import com.cursocron.domain.model.KpiScope;
import com.cursocron.domain.model.ParetoBlock;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ParetoKpiCalculatorTest {

    private final ParetoKpiCalculator calculator = new DefaultParetoKpiCalculator();
    private final UUID planId = UUID.randomUUID();

    @Test
    void shouldIsolatePrincipalBlockByDefaultAndIncludeLowRiskOnlyInConsolidado() {
        List<TopicMetricsInput> metrics = List.of(
                new TopicMetricsInput(UUID.randomUUID(), ParetoBlock.PRINCIPAL, 100, false, 40, 32),
                new TopicMetricsInput(UUID.randomUUID(), ParetoBlock.PRINCIPAL, 200, false, 60, 45),
                new TopicMetricsInput(UUID.randomUUID(), ParetoBlock.BAIXO_RISCO, 50, false, 50, 50)
        );

        ParetoKpiSnapshot principal = calculator.calculate(planId, KpiScope.PRINCIPAL, metrics);
        assertThat(principal.planId()).isEqualTo(planId);
        assertThat(principal.scope()).isEqualTo(KpiScope.PRINCIPAL);
        assertThat(principal.metaTotalQuestoes()).isEqualTo(300);
        assertThat(principal.questoesRealizadas()).isEqualTo(100);
        // (40 + 60) / 300 * 100 = 33.333... -> 33.3
        assertThat(principal.progressoGeralPercent()).isEqualByComparingTo(new BigDecimal("33.3"));
        // (32 + 45) / 100 * 100 = 77.0
        assertThat(principal.mediaAcertosPercent()).isEqualByComparingTo(new BigDecimal("77.0"));
        assertThat(principal.hasAnsweredQuestions()).isTrue();

        ParetoKpiSnapshot consolidado = calculator.calculate(planId, KpiScope.CONSOLIDADO, metrics);
        assertThat(consolidado.scope()).isEqualTo(KpiScope.CONSOLIDADO);
        assertThat(consolidado.metaTotalQuestoes()).isEqualTo(350);
        assertThat(consolidado.questoesRealizadas()).isEqualTo(150);
        // (40 + 60 + 50) / 350 * 100 = 42.857... -> 42.9
        assertThat(consolidado.progressoGeralPercent()).isEqualByComparingTo(new BigDecimal("42.9"));
        // (32 + 45 + 50) / 150 * 100 = 84.666... -> 84.7
        assertThat(consolidado.mediaAcertosPercent()).isEqualByComparingTo(new BigDecimal("84.7"));
        assertThat(consolidado.hasAnsweredQuestions()).isTrue();
    }

    @Test
    void shouldCapIndividualTopicProgressAtGoalWhilePreservingRealTotalsAndAccuracy() {
        // FR-011: Topic A exceeds its goal (150/100), Topic B has 0/100.
        // Progress must be (min(150, 100) + min(0, 100)) / 200 = 50.0% (NOT 75.0%).
        // Realized questions = 150, accuracy = 120 / 150 = 80.0%.
        List<TopicMetricsInput> metrics = List.of(
                new TopicMetricsInput(UUID.randomUUID(), ParetoBlock.PRINCIPAL, 100, false, 150, 120),
                new TopicMetricsInput(UUID.randomUUID(), ParetoBlock.PRINCIPAL, 100, false, 0, 0)
        );

        ParetoKpiSnapshot snapshot = calculator.calculate(planId, KpiScope.PRINCIPAL, metrics);
        assertThat(snapshot.metaTotalQuestoes()).isEqualTo(200);
        assertThat(snapshot.questoesRealizadas()).isEqualTo(150);
        assertThat(snapshot.progressoGeralPercent()).isEqualByComparingTo(new BigDecimal("50.0"));
        assertThat(snapshot.mediaAcertosPercent()).isEqualByComparingTo(new BigDecimal("80.0"));
        assertThat(snapshot.hasAnsweredQuestions()).isTrue();
    }

    @Test
    void shouldReturnSafeZerosWhenNoQuestionsAnswered() {
        List<TopicMetricsInput> metrics = List.of(
                new TopicMetricsInput(UUID.randomUUID(), ParetoBlock.PRINCIPAL, 120, false, 0, 0)
        );

        ParetoKpiSnapshot snapshot = calculator.calculate(planId, KpiScope.PRINCIPAL, metrics);
        assertThat(snapshot.metaTotalQuestoes()).isEqualTo(120);
        assertThat(snapshot.questoesRealizadas()).isZero();
        assertThat(snapshot.progressoGeralPercent()).isEqualByComparingTo(new BigDecimal("0.0"));
        assertThat(snapshot.mediaAcertosPercent()).isEqualByComparingTo(new BigDecimal("0.0"));
        assertThat(snapshot.hasAnsweredQuestions()).isFalse();
    }

    @Test
    void shouldReturnSafeZerosWhenTotalGoalIsZeroAndAvoidDivisionByZero() {
        List<TopicMetricsInput> metrics = List.of(
                new TopicMetricsInput(UUID.randomUUID(), ParetoBlock.PRINCIPAL, 0, false, 15, 12)
        );

        ParetoKpiSnapshot snapshot = calculator.calculate(planId, KpiScope.PRINCIPAL, metrics);
        assertThat(snapshot.metaTotalQuestoes()).isZero();
        assertThat(snapshot.questoesRealizadas()).isEqualTo(15);
        assertThat(snapshot.progressoGeralPercent()).isEqualByComparingTo(new BigDecimal("0.0"));
        assertThat(snapshot.mediaAcertosPercent()).isEqualByComparingTo(new BigDecimal("80.0"));
        assertThat(snapshot.hasAnsweredQuestions()).isTrue();

        ParetoKpiSnapshot emptySnapshot = calculator.calculate(planId, KpiScope.PRINCIPAL, List.of());
        assertThat(emptySnapshot.metaTotalQuestoes()).isZero();
        assertThat(emptySnapshot.questoesRealizadas()).isZero();
        assertThat(emptySnapshot.progressoGeralPercent()).isEqualByComparingTo(new BigDecimal("0.0"));
        assertThat(emptySnapshot.mediaAcertosPercent()).isEqualByComparingTo(new BigDecimal("0.0"));
        assertThat(emptySnapshot.hasAnsweredQuestions()).isFalse();
    }

    @Test
    void shouldPreserveArchivedTopicsWithHistoryAndExcludeArchivedTopicsWithoutHistory() {
        List<TopicMetricsInput> metrics = List.of(
                new TopicMetricsInput(UUID.randomUUID(), ParetoBlock.PRINCIPAL, 100, false, 50, 40),
                new TopicMetricsInput(UUID.randomUUID(), ParetoBlock.PRINCIPAL, 100, true, 50, 30),
                new TopicMetricsInput(UUID.randomUUID(), ParetoBlock.PRINCIPAL, 80, true, 0, 0)
        );

        ParetoKpiSnapshot snapshot = calculator.calculate(planId, KpiScope.PRINCIPAL, metrics);
        // Active (100, 50/40) + archived with history (100, 50/30); archived without history (80, 0/0) excluded
        assertThat(snapshot.metaTotalQuestoes()).isEqualTo(200);
        assertThat(snapshot.questoesRealizadas()).isEqualTo(100);
        assertThat(snapshot.progressoGeralPercent()).isEqualByComparingTo(new BigDecimal("50.0"));
        assertThat(snapshot.mediaAcertosPercent()).isEqualByComparingTo(new BigDecimal("70.0"));
    }

    @Test
    void shouldApplyBigDecimalHalfUpRoundingToOneDecimalPlace() {
        // 1 / 8 = 12.5%, 2 / 3 = 66.666... -> 66.7%, 1 / 6 = 16.666... -> 16.7%
        // 3 / 200 = 1.5%, 1 / 200 = 0.5%
        List<TopicMetricsInput> metrics = List.of(
                new TopicMetricsInput(UUID.randomUUID(), ParetoBlock.PRINCIPAL, 3, false, 2, 1),
                new TopicMetricsInput(UUID.randomUUID(), ParetoBlock.PRINCIPAL, 5, false, 1, 1)
        );

        ParetoKpiSnapshot snapshot = calculator.calculate(planId, KpiScope.PRINCIPAL, metrics);
        // progress = (2 + 1) / 8 * 100 = 37.5
        assertThat(snapshot.progressoGeralPercent()).isEqualByComparingTo(new BigDecimal("37.5"));
        assertThat(snapshot.progressoGeralPercent().scale()).isEqualTo(1);
        // accuracy = 2 / 3 * 100 = 66.666... -> 66.7
        assertThat(snapshot.mediaAcertosPercent()).isEqualByComparingTo(new BigDecimal("66.7"));
        assertThat(snapshot.mediaAcertosPercent().scale()).isEqualTo(1);

        // Exact HALF_UP boundary: 5 / 2000 * 100 = 0.25 -> 0.3
        assertThat(calculator.calculateTopicAccuracy(2000, 5))
                .isEqualByComparingTo(new BigDecimal("0.3"));
        assertThat(calculator.calculateTopicAccuracy(0, 0))
                .isEqualByComparingTo(new BigDecimal("0.0"));
    }

    @Test
    void shouldRejectNullScopeNegativeValuesAndCorrectGreaterThanDone() {
        assertThatThrownBy(() -> calculator.calculate(planId, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> calculator.calculate(null, KpiScope.PRINCIPAL, List.of()))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new TopicMetricsInput(UUID.randomUUID(), ParetoBlock.PRINCIPAL, -1, false, 0, 0))
                .isInstanceOf(DomainValidationException.class);

        assertThatThrownBy(() -> new TopicMetricsInput(UUID.randomUUID(), ParetoBlock.PRINCIPAL, 10, false, -5, 0))
                .isInstanceOf(DomainValidationException.class);

        assertThatThrownBy(() -> new TopicMetricsInput(UUID.randomUUID(), ParetoBlock.PRINCIPAL, 10, false, 5, -1))
                .isInstanceOf(DomainValidationException.class);

        assertThatThrownBy(() -> new TopicMetricsInput(UUID.randomUUID(), ParetoBlock.PRINCIPAL, 10, false, 10, 11))
                .isInstanceOf(DomainValidationException.class);

        assertThatThrownBy(() -> calculator.calculateTopicAccuracy(-1, 0))
                .isInstanceOf(DomainValidationException.class);

        assertThatThrownBy(() -> calculator.calculateTopicAccuracy(10, -1))
                .isInstanceOf(DomainValidationException.class);

        assertThatThrownBy(() -> calculator.calculateTopicAccuracy(10, 12))
                .isInstanceOf(DomainValidationException.class);
    }
}

