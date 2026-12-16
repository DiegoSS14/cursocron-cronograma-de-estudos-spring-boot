import { apiRequest } from "./client";
import type {
  CheckInResultResponse,
  CompleteSessionRequest,
  MissSessionRequest,
  MissSessionResultResponse,
  ScheduledSessionResponse,
  UpdateSessionPeriodRequest,
  UpdateSessionTimeRequest,
} from "./types";

export interface ListSessionsParams {
  from: string;
  to: string;
  planId?: string;
  scheduleId?: string;
  includePausedSchedules?: boolean;
}

export function listSessions(
  params: ListSessionsParams
): Promise<ScheduledSessionResponse[]> {
  return apiRequest<ScheduledSessionResponse[]>("/sessions", {
    query: {
      from: params.from,
      to: params.to,
      planId: params.planId,
      scheduleId: params.scheduleId,
      includePausedSchedules: params.includePausedSchedules ?? false,
    },
  });
}

export function updateSessionPeriod(
  sessionId: string,
  payload: UpdateSessionPeriodRequest
): Promise<ScheduledSessionResponse> {
  return apiRequest<ScheduledSessionResponse>(`/sessions/${sessionId}/period`, {
    method: "PATCH",
    body: payload,
  });
}

export function updateSessionTime(
  sessionId: string,
  payload: UpdateSessionTimeRequest
): Promise<ScheduledSessionResponse> {
  return apiRequest<ScheduledSessionResponse>(`/sessions/${sessionId}/time`, {
    method: "PATCH",
    body: payload,
  });
}

export function completeSession(
  sessionId: string,
  payload: CompleteSessionRequest
): Promise<CheckInResultResponse> {
  return apiRequest<CheckInResultResponse>(`/sessions/${sessionId}/complete`, {
    method: "POST",
    body: payload,
  });
}

export function missSession(
  sessionId: string,
  payload: MissSessionRequest
): Promise<MissSessionResultResponse> {
  return apiRequest<MissSessionResultResponse>(`/sessions/${sessionId}/miss`, {
    method: "POST",
    body: payload,
  });
}
