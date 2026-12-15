import { apiRequest } from "./client";
import type {
  ArchiveTopicRequest,
  CreatePlanRequest,
  CreateTopicRequest,
  KpiScope,
  PlanStatus,
  ReorderTopicsRequest,
  StudyPlanDetailResponse,
  StudyPlanSummaryResponse,
  StudyTopicResponse,
  UpdatePlanRequest,
  UpdatePlanStatusRequest,
  UpdateTopicRequest,
} from "./types";

export function listPlans(
  status?: PlanStatus
): Promise<StudyPlanSummaryResponse[]> {
  return apiRequest<StudyPlanSummaryResponse[]>("/plans", {
    query: status ? { status } : undefined,
  });
}

export function getPlanDetail(
  planId: string,
  options?: { scope?: KpiScope; includeArchivedTopics?: boolean }
): Promise<StudyPlanDetailResponse> {
  return apiRequest<StudyPlanDetailResponse>(`/plans/${planId}`, {
    query: {
      scope: options?.scope ?? "PRINCIPAL",
      includeArchivedTopics: options?.includeArchivedTopics ?? false,
    },
  });
}

export function createPlan(
  payload: CreatePlanRequest
): Promise<StudyPlanDetailResponse> {
  return apiRequest<StudyPlanDetailResponse>("/plans", {
    method: "POST",
    body: payload,
  });
}

export function updatePlan(
  planId: string,
  payload: UpdatePlanRequest
): Promise<StudyPlanSummaryResponse> {
  return apiRequest<StudyPlanSummaryResponse>(`/plans/${planId}`, {
    method: "PUT",
    body: payload,
  });
}

export function updatePlanStatus(
  planId: string,
  payload: UpdatePlanStatusRequest
): Promise<StudyPlanSummaryResponse> {
  return apiRequest<StudyPlanSummaryResponse>(`/plans/${planId}/status`, {
    method: "PATCH",
    body: payload,
  });
}

export function deletePlan(planId: string): Promise<void> {
  return apiRequest<void>(`/plans/${planId}`, {
    method: "DELETE",
  });
}

export function createTopic(
  planId: string,
  payload: CreateTopicRequest
): Promise<StudyTopicResponse> {
  return apiRequest<StudyTopicResponse>(`/plans/${planId}/topics`, {
    method: "POST",
    body: payload,
  });
}

export function reorderTopics(
  planId: string,
  payload: ReorderTopicsRequest
): Promise<void> {
  return apiRequest<void>(`/plans/${planId}/topics/reorder`, {
    method: "PATCH",
    body: payload,
  });
}

export function updateTopic(
  topicId: string,
  payload: UpdateTopicRequest
): Promise<StudyTopicResponse> {
  return apiRequest<StudyTopicResponse>(`/topics/${topicId}`, {
    method: "PUT",
    body: payload,
  });
}

export function archiveTopic(
  topicId: string,
  payload: ArchiveTopicRequest
): Promise<StudyTopicResponse> {
  return apiRequest<StudyTopicResponse>(`/topics/${topicId}/archive`, {
    method: "PATCH",
    body: payload,
  });
}

export function deleteTopic(topicId: string): Promise<void> {
  return apiRequest<void>(`/topics/${topicId}`, {
    method: "DELETE",
  });
}
