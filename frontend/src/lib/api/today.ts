import { apiRequest } from "./client";
import { getLocalReferenceDate, getLocalTimezone } from "@/lib/date/formatters";
import type {
  KpiScope,
  PlanKpisResponse,
  TodayDashboardResponse,
} from "./types";

export interface TodayDashboardParams {
  planId?: string;
  scheduleId?: string;
  scope?: KpiScope;
  referenceDate?: string;
  timezone?: string;
}

export function getPlanKpis(
  planId: string,
  scope: KpiScope = "PRINCIPAL"
): Promise<PlanKpisResponse> {
  return apiRequest<PlanKpisResponse>(`/plans/${planId}/kpis`, {
    query: { scope },
  });
}

export function getTodayDashboard(
  params: TodayDashboardParams = {}
): Promise<TodayDashboardResponse> {
  const referenceDate = params.referenceDate ?? getLocalReferenceDate();
  const timezone = params.timezone ?? getLocalTimezone();
  const scope = params.scope ?? "PRINCIPAL";

  return apiRequest<TodayDashboardResponse>("/today", {
    query: {
      planId: params.planId,
      scheduleId: params.scheduleId,
      scope,
      referenceDate,
      timezone,
    },
  });
}
