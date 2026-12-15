package com.cursocron.interfaces.rest.dto;

import com.cursocron.application.usecase.StudyPlanManagementService.PlanKpisView;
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
    public static PlanKpisResponse from(PlanKpisView view) {
        return new PlanKpisResponse(
                view.planId(),
                view.scope(),
                view.metaTotalQuestoes(),
                view.questoesRealizadas(),
                view.progressoGeralPercent().doubleValue(),
                view.mediaAcertosPercent().doubleValue(),
                view.hasAnsweredQuestions()
        );
    }
}

