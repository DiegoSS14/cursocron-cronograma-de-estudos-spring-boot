package com.cursocron.domain.kpi;

import com.cursocron.domain.model.KpiScope;

import java.math.BigDecimal;
import java.util.UUID;

public record ParetoKpiSnapshot(
        UUID planId,
        KpiScope scope,
        int metaTotalQuestoes,
        int questoesRealizadas,
        BigDecimal progressoGeralPercent,
        BigDecimal mediaAcertosPercent,
        boolean hasAnsweredQuestions
) {}

