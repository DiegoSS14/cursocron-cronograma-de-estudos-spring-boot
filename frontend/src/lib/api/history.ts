import { apiRequest } from "./client";
import type {
  CheckInResultResponse,
  ExecutionLogPageResponse,
  ExecutionOutcome,
  PunctualCheckInRequest,
} from "./types";

export interface GetPlanHistoryParams {
  topicId?: string;
  scheduleId?: string;
  outcome?: ExecutionOutcome;
  page?: number;
  size?: number;
}

export function recordPunctualCheckIn(
  topicId: string,
  payload: PunctualCheckInRequest
): Promise<CheckInResultResponse> {
  return apiRequest<CheckInResultResponse>(
    `/topics/${topicId}/punctual-check-ins`,
    {
      method: "POST",
      body: payload,
    }
  );
}

export function getPlanHistory(
  planId: string,
  params?: GetPlanHistoryParams
): Promise<ExecutionLogPageResponse> {
  return apiRequest<ExecutionLogPageResponse>(`/plans/${planId}/history`, {
    query: params
      ? {
          topicId: params.topicId,
          scheduleId: params.scheduleId,
          outcome: params.outcome,
          page: params.page,
          size: params.size,
        }
      : undefined,
  });
}
