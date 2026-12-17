"use client";

import { BarChart3, CheckCircle2, Flag, TrendingUp } from "lucide-react";
import type { PlanKpisResponse } from "@/lib/api/types";
import { formatIntegerPtBr, formatPercentPtBr } from "@/lib/date/formatters";

interface KpiHeaderGridProps {
  kpis: PlanKpisResponse | null;
  loading?: boolean;
}

function clampPercent(value: number | null | undefined): number {
  if (typeof value !== "number" || !Number.isFinite(value)) {
    return 0;
  }
  return Math.max(0, Math.min(100, value));
}


export function KpiHeaderGrid({ kpis, loading = false }: KpiHeaderGridProps) {
  if (loading && !kpis) {
    return (
      <section
        aria-label="Indicadores de desempenho"
        aria-busy="true"
        className="flex flex-col gap-2.5"
      >
        <div className="h-5 w-44 rounded-full bg-surface-subtle animate-pulse" />
        <div className="grid grid-cols-2 lg:grid-cols-4 gap-3 lg:gap-4">
          {[0, 1, 2, 3].map((idx) => (
            <div
              key={idx}
              className="h-[92px] rounded-xl bg-surface border border-outline p-4 animate-pulse"
            />
          ))}
        </div>
      </section>
    );
  }

  const scope = kpis?.scope ?? "PRINCIPAL";
  const scopeLabel =
    scope === "PRINCIPAL" ? "Bloco Principal (80/20)" : "Consolidado";
  const scopeHelper =
    scope === "PRINCIPAL"
      ? "Somente tópicos decisivos 80/20"
      : "Bloco Principal + Baixo Risco";

  const metaTotal = kpis?.metaTotalQuestoes ?? 0;
  const realizadas = kpis?.questoesRealizadas ?? 0;
  const progresso = clampPercent(kpis?.progressoGeralPercent);
  const hasAnswered = Boolean(kpis?.hasAnsweredQuestions && realizadas > 0);
  const mediaAcertos = clampPercent(kpis?.mediaAcertosPercent);

  const accuracyStatus = !hasAnswered
    ? null
    : mediaAcertos >= 75
      ? {
          label: "No alvo",
          className: "bg-success-container text-success-on-container",
        }
      : {
          label: "Em evolução",
          className: "bg-warning-container text-warning-on-container",
        };

  return (
    <section
      aria-label="Indicadores de desempenho"
      className="flex flex-col gap-2.5"
    >
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <span
            data-testid="kpi-scope-badge"
            role="status"
            className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-[11px] font-semibold tracking-wide ${
              scope === "PRINCIPAL"
                ? "bg-primary-container text-primary-on-container"
                : "bg-surface-subtle text-on-surface-subtle border border-outline"
            }`}
          >
            {scopeLabel}
          </span>
          <span className="text-xs text-muted">{scopeHelper}</span>
        </div>
      </div>

      <div className="grid grid-cols-2 lg:grid-cols-4 gap-3 lg:gap-4 items-stretch">
        {/* KPI 1: Meta Total de Questões */}
        <article className="h-full bg-surface border border-outline rounded-xl p-4 flex flex-col justify-between gap-2 shadow-sm">
          <header className="flex items-center justify-between gap-1.5">
            <span className="text-xs font-medium text-muted">
              Meta Total de Questões
            </span>
            <Flag className="w-4 h-4 text-muted shrink-0" aria-hidden="true" />
          </header>
          <p
            data-testid="kpi-meta-total"
            className="text-lg font-semibold tracking-tight text-on-surface tabular-nums"
          >
            {formatIntegerPtBr(metaTotal)}{" "}
            <span className="text-xs font-medium text-muted">questões</span>
          </p>
        </article>

        {/* KPI 2: Questões Realizadas */}
        <article className="h-full bg-surface border border-outline rounded-xl p-4 flex flex-col justify-between gap-2 shadow-sm">
          <header className="flex items-center justify-between gap-1.5">
            <span className="text-xs font-medium text-muted">
              Questões Realizadas
            </span>
            <CheckCircle2
              className="w-4 h-4 text-primary shrink-0"
              aria-hidden="true"
            />
          </header>
          <p
            data-testid="kpi-questoes-realizadas"
            className="text-lg font-semibold tracking-tight text-on-surface tabular-nums"
          >
            {formatIntegerPtBr(realizadas)}{" "}
            <span className="text-xs font-medium text-muted">feitas</span>
          </p>
        </article>

        {/* KPI 3: Progresso Geral (%) */}
        <article className="h-full bg-surface border border-outline rounded-xl p-4 flex flex-col justify-between gap-2 shadow-sm">
          <header className="flex items-center justify-between gap-1.5">
            <span className="text-xs font-medium text-muted">
              Progresso Geral
            </span>
            <TrendingUp
              className="w-4 h-4 text-primary shrink-0"
              aria-hidden="true"
            />
          </header>
          <div className="flex flex-col gap-2">
            <p
              data-testid="kpi-progresso-geral"
              className="text-lg font-semibold tracking-tight text-on-surface tabular-nums"
            >
              {formatPercentPtBr(progresso)}
            </p>
            <div
              role="progressbar"
              aria-label="Progresso geral das questões"
              aria-valuenow={progresso}
              aria-valuemin={0}
              aria-valuemax={100}
              className="w-full h-1.5 rounded-full bg-surface-subtle overflow-hidden"
            >
              <div
                className="h-full bg-primary rounded-full transition-all duration-200"
                style={{ width: `${progresso}%` }}
              />
            </div>
          </div>
        </article>

        {/* KPI 4: Média de Acertos (%) */}
        <article className="h-full bg-surface border border-outline rounded-xl p-4 flex flex-col justify-between gap-2 shadow-sm">
          <header className="flex items-center justify-between gap-1.5">
            <span className="text-xs font-medium text-muted">
              Média de Acertos
            </span>
            <BarChart3
              className="w-4 h-4 text-success-on-container shrink-0"
              aria-hidden="true"
            />
          </header>
          <div className="flex flex-col items-start gap-1 sm:flex-row sm:items-center sm:justify-between">
            <p
              data-testid="kpi-media-acertos"
              className="text-lg font-semibold tracking-tight text-on-surface tabular-nums"
            >
              {hasAnswered ? formatPercentPtBr(mediaAcertos) : "—"}
            </p>
            {accuracyStatus ? (
              <span
                role="status"
                className={`inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-medium shrink-0 ${accuracyStatus.className}`}
              >
                {accuracyStatus.label}
              </span>
            ) : (
              <span className="text-[11px] text-muted">Sem registros</span>
            )}
          </div>
        </article>
      </div>
    </section>
  );
}
