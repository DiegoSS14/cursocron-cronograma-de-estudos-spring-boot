package com.cursocron.interfaces.rest.dto;

import com.cursocron.application.usecase.StudyPlanManagementService.PlanDetailView;
import com.cursocron.domain.model.PlanOrigin;
import com.cursocron.domain.model.PlanStatus;
import com.cursocron.domain.model.StudyPlan;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record StudyPlanDetailResponse(
        UUID id,
        String title,
        String targetExam,
        PlanStatus status,
        PlanOrigin origin,
        OffsetDateTime createdAt,
        PlanKpisResponse kpis,
        List<StudyTopicResponse> principalTopics,
        List<StudyTopicResponse> lowRiskTopics
) {
    public static StudyPlanDetailResponse from(PlanDetailView view) {
        StudyPlan plan = view.plan();
        return new StudyPlanDetailResponse(
                plan.id(),
                plan.title(),
                plan.targetExam(),
                plan.status(),
                plan.origin(),
                plan.createdAt(),
                PlanKpisResponse.from(view.kpis()),
                view.principalTopics().stream().map(StudyTopicResponse::from).toList(),
                view.lowRiskTopics().stream().map(StudyTopicResponse::from).toList()
        );
    }
}

