package com.cursocron.interfaces.rest.dto;

import com.cursocron.application.usecase.StudyPlanManagementService.PlanSummaryView;
import com.cursocron.domain.model.PlanOrigin;
import com.cursocron.domain.model.PlanStatus;
import com.cursocron.domain.model.StudyPlan;

import java.time.OffsetDateTime;
import java.util.UUID;

public record StudyPlanSummaryResponse(
        UUID id,
        String title,
        String targetExam,
        PlanStatus status,
        PlanOrigin origin,
        OffsetDateTime createdAt,
        int principalTopicsCount,
        int lowRiskTopicsCount
) {
    public static StudyPlanSummaryResponse from(PlanSummaryView view) {
        StudyPlan plan = view.plan();
        return new StudyPlanSummaryResponse(
                plan.id(),
                plan.title(),
                plan.targetExam(),
                plan.status(),
                plan.origin(),
                plan.createdAt(),
                view.principalTopicsCount(),
                view.lowRiskTopicsCount()
        );
    }
}

