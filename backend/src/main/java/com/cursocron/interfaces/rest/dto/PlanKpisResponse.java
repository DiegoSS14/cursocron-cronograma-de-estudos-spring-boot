package com.cursocron.interfaces.rest.dto;

import com.cursocron.domain.kpi.ParetoKpiSnapshot;
import com.cursocron.domain.model.KpiScope;

import java.util.UUID;

public record PlanKpisResponse(
        UUID planId,
        KpiScope scope,
        int metaTotalQuestoes,
        int questoesRealizadas,
        double progressoGeralPercent,
        double mediaAcertosPercent,
        boolean hasAnsweredQuestions
) {
    public static PlanKpisResponse from(ParetoKpiSnapshot snapshot) {
        return new PlanKpisResponse(
                snapshot.planId(),
                snapshot.scope(),
                snapshot.metaTotalQuestoes(),
                snapshot.questoesRealizadas(),
                snapshot.progressoGeralPercent().doubleValue(),
                snapshot.mediaAcertosPercent().doubleValue(),
                snapshot.hasAnsweredQuestions()
        );
    }
}
