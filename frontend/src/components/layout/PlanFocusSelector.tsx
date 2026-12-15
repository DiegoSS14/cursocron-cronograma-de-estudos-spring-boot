"use client";

import Link from "next/link";
import { ChevronDown, Layers } from "lucide-react";
import type { StudyPlanSummaryResponse } from "@/lib/api/types";

interface PlanFocusSelectorProps {
  plans: StudyPlanSummaryResponse[];
  activePlan: StudyPlanSummaryResponse | null;
  onSelectPlan: (planId: string) => void;
  formattedDateLabel?: string;
}

export function PlanFocusSelector({
  plans,
  activePlan,
  onSelectPlan,
  formattedDateLabel,
}: PlanFocusSelectorProps) {
  if (!activePlan) {
    return (
      <div className="flex flex-col gap-1">
        <h1 className="text-2xl font-semibold tracking-tight text-on-canvas">
          Hoje — Execução Diária
        </h1>
        {formattedDateLabel ? (
          <p className="text-[13px] text-muted capitalize">
            {formattedDateLabel}
          </p>
        ) : null}
      </div>
    );
  }

  const originLabel =
    activePlan.origin === "AI_GENERATED" ? "Plano IA" : "Plano Manual";

  return (
    <div className="flex flex-col gap-1.5 min-w-0">
      <div className="flex flex-wrap items-center gap-2">
        {plans.length > 1 ? (
          <div className="relative inline-flex items-center max-w-full">
            <label htmlFor="plan-focus-select" className="sr-only">
              Plano de estudos em foco
            </label>
            <select
              id="plan-focus-select"
              value={activePlan.id}
              onChange={(event) => onSelectPlan(event.target.value)}
              className="appearance-none bg-transparent pr-7 text-xl sm:text-2xl font-semibold tracking-tight text-on-canvas focus:outline-none focus-visible:ring-2 focus-visible:ring-primary rounded cursor-pointer truncate max-w-[280px] sm:max-w-[440px]"
            >
              {plans.map((plan) => (
                <option
                  key={plan.id}
                  value={plan.id}
                  className="bg-surface text-on-surface text-sm font-medium"
                >
                  {plan.title} — {plan.targetExam}
                </option>
              ))}
            </select>
            <ChevronDown
              className="w-5 h-5 text-muted pointer-events-none absolute right-0.5"
              aria-hidden="true"
            />
          </div>
        ) : (
          <h1 className="text-xl sm:text-2xl font-semibold tracking-tight text-on-canvas truncate">
            {activePlan.title}
          </h1>
        )}

        <span
          role="status"
          className="inline-flex items-center px-2.5 py-0.5 rounded-full bg-surface-subtle text-on-surface-subtle text-xs font-medium shrink-0"
        >
          {originLabel}
        </span>
      </div>

      <div className="flex flex-wrap items-center gap-x-2 gap-y-1 text-[13px] text-muted">
        <span className="font-medium text-on-surface-subtle">
          {activePlan.targetExam}
        </span>
        {formattedDateLabel ? (
          <>
            <span aria-hidden="true">·</span>
            <span className="capitalize">{formattedDateLabel}</span>
          </>
        ) : null}
        <span aria-hidden="true" className="hidden sm:inline">
          ·
        </span>
        <Link
          href="/plans"
          className="hidden sm:inline-flex items-center gap-1 text-primary hover:underline font-medium"
        >
          <Layers className="w-3.5 h-3.5" aria-hidden="true" />
          <span>Gerenciar plano</span>
        </Link>
      </div>
    </div>
  );
}
