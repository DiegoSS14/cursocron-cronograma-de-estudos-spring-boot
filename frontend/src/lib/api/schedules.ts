import { apiRequest } from "./client";
import type {
  CalendarExceptionDto,
  CreateScheduleRequest,
  CyclicScheduleDetailResponse,
  CyclicScheduleResponse,
  DaySlotDto,
  DaySlotResponse,
  DaySlotTopicResponse,
  ScheduleStatus,
  ScheduleWarningCode,
  UpdateScheduleRequest,
  UpdateScheduleStatusRequest,
  WeekDaySlotsDto,
  WeekDaySlotsResponse,
} from "./types";

export type {
  CalendarExceptionDto,
  CreateScheduleRequest,
  CyclicScheduleDetailResponse,
  CyclicScheduleResponse,
  DaySlotDto,
  DaySlotResponse,
  DaySlotTopicResponse,
  ScheduleWarningCode,
  UpdateScheduleRequest,
  UpdateScheduleStatusRequest,
  WeekDaySlotsDto,
  WeekDaySlotsResponse,
};

export function listSchedules(filters?: {
  planId?: string;
  status?: ScheduleStatus;
}): Promise<CyclicScheduleResponse[]> {
  return apiRequest<CyclicScheduleResponse[]>("/schedules", {
    query: filters
      ? {
          planId: filters.planId,
          status: filters.status,
        }
      : undefined,
  });
}

export function getScheduleDetail(
  scheduleId: string
): Promise<CyclicScheduleDetailResponse> {
  return apiRequest<CyclicScheduleDetailResponse>(`/schedules/${scheduleId}`);
}

export function createSchedule(
  payload: CreateScheduleRequest
): Promise<CyclicScheduleDetailResponse> {
  return apiRequest<CyclicScheduleDetailResponse>("/schedules", {
    method: "POST",
    body: payload,
  });
}

export function updateSchedule(
  scheduleId: string,
  payload: UpdateScheduleRequest
): Promise<CyclicScheduleDetailResponse> {
  return apiRequest<CyclicScheduleDetailResponse>(`/schedules/${scheduleId}`, {
    method: "PUT",
    body: payload,
  });
}

export function updateScheduleStatus(
  scheduleId: string,
  payload: UpdateScheduleStatusRequest
): Promise<CyclicScheduleResponse> {
  return apiRequest<CyclicScheduleResponse>(`/schedules/${scheduleId}/status`, {
    method: "PATCH",
    body: payload,
  });
}

export function deleteSchedule(scheduleId: string): Promise<void> {
  return apiRequest<void>(`/schedules/${scheduleId}`, {
    method: "DELETE",
  });
}
