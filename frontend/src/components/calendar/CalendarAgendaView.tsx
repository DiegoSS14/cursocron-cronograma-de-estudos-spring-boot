"use client";

import { useMemo } from "react";
import {
  AlertTriangle,
  CalendarDays,
  ChevronLeft,
  ChevronRight,
  Clock,
  Pencil,
  Plus,
  Repeat,
  RotateCcw,
  Trash2,
  XCircle,
} from "lucide-react";
import type {
  CyclicScheduleResponse,
  ScheduledSessionResponse,
} from "@/lib/api/types";
import {
  formatDatePtBr,
  formatTimeRange,
  getLocalReferenceDate,
} from "@/lib/date/formatters";

export type CalendarViewMode = "month" | "week" | "day";

interface CalendarAgendaViewProps {
  viewMode: CalendarViewMode;
  onViewModeChange: (mode: CalendarViewMode) => void;
  selectedDate: string; // YYYY-MM-DD
  onSelectDate: (date: string) => void;
  onNavigatePeriod: (direction: -1 | 1) => void;
  onJumpToday: () => void;
  schedules: CyclicScheduleResponse[];
  filterScheduleId: string | "ALL";
  onFilterScheduleChange: (scheduleId: string | "ALL") => void;
  includePausedSchedules: boolean;
  onToggleIncludePaused: (value: boolean) => void;
  sessions: ScheduledSessionResponse[];
  loading: boolean;
  onEditSessionPeriod: (session: ScheduledSessionResponse) => void;
  onMissSession?: (session: ScheduledSessionResponse) => void;
  onReopenSession?: (session: ScheduledSessionResponse) => void;
  onDeleteSession?: (session: ScheduledSessionResponse) => void;
  onAddForDate?: (date: string) => void;
}

const WEEKDAY_HEADERS = ["SEG", "TER", "QUA", "QUI", "SEX", "SÁB", "DOM"];

const SCHEDULE_DOT_COLORS = [
  "bg-indigo-500",
  "bg-emerald-500",
  "bg-amber-500",
  "bg-sky-500",
  "bg-rose-500",
  "bg-violet-500",
];

function parseIsoDateUtc(dateStr: string): Date {
  const [y, m, d] = dateStr.split("-").map(Number);
  return new Date(Date.UTC(y, m - 1, d, 12, 0, 0));
}

function toIsoDateUtc(date: Date): string {
  const y = date.getUTCFullYear();
  const m = String(date.getUTCMonth() + 1).padStart(2, "0");
  const d = String(date.getUTCDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

function addDaysIso(dateStr: string, delta: number): string {
  const d = parseIsoDateUtc(dateStr);
  d.setUTCDate(d.getUTCDate() + delta);
  return toIsoDateUtc(d);
}

function getMondayOfWeek(dateStr: string): string {
  const d = parseIsoDateUtc(dateStr);
  const dow = d.getUTCDay(); // 0=Sun..6=Sat
  const diffToMonday = dow === 0 ? -6 : 1 - dow;
  d.setUTCDate(d.getUTCDate() + diffToMonday);
  return toIsoDateUtc(d);
}

function buildMonthGrid(anchorDateStr: string): {
  days: string[];
  currentMonthIndex: number;
  label: string;
} {
  const anchor = parseIsoDateUtc(anchorDateStr);
  const year = anchor.getUTCFullYear();
  const month = anchor.getUTCMonth();

  const firstOfMonth = new Date(Date.UTC(year, month, 1, 12, 0, 0));
  const lastOfMonth = new Date(Date.UTC(year, month + 1, 0, 12, 0, 0));

  const startIso = getMondayOfWeek(toIsoDateUtc(firstOfMonth));
  const lastIso = toIsoDateUtc(lastOfMonth);

  const days: string[] = [];
  let cursor = startIso;
  while (cursor <= lastIso || days.length % 7 !== 0) {
    days.push(cursor);
    cursor = addDaysIso(cursor, 1);
    if (days.length >= 42) break;
  }

  const label = new Intl.DateTimeFormat("pt-BR", {
    month: "long",
    year: "numeric",
    timeZone: "UTC",
  }).format(firstOfMonth);

  return {
    days,
    currentMonthIndex: month,
    label: label.charAt(0).toUpperCase() + label.slice(1),
  };
}

function statusPillClasses(status: ScheduledSessionResponse["status"]): string {
  if (status === "CONCLUIDO") {
    return "bg-success-container text-success-on-container";
  }
  if (status === "NAO_CONCLUIDO") {
    return "bg-warning-container text-warning-on-container";
  }
  return "bg-primary-container text-primary-on-container";
}

function statusLabel(status: ScheduledSessionResponse["status"]): string {
  if (status === "CONCLUIDO") return "Concluído";
  if (status === "NAO_CONCLUIDO") return "Não concluído";
  return "Pendente";
}

function statusDotClass(session: ScheduledSessionResponse): string {
  if (session.hasTimeConflict) return "bg-error";
  if (session.status === "CONCLUIDO") return "bg-success";
  if (session.status === "NAO_CONCLUIDO") return "bg-warning";
  return "bg-primary";
}

export function CalendarAgendaView({
  viewMode,
  onViewModeChange,
  selectedDate,
  onSelectDate,
  onNavigatePeriod,
  onJumpToday,
  schedules,
  filterScheduleId,
  onFilterScheduleChange,
  includePausedSchedules,
  onToggleIncludePaused,
  sessions,
  loading,
  onEditSessionPeriod,
  onMissSession,
  onReopenSession,
  onDeleteSession,
  onAddForDate,
}: CalendarAgendaViewProps) {
  const todayIso = getLocalReferenceDate();

  const scheduleColorMap = useMemo(() => {
    const map = new Map<string, string>();
    schedules.forEach((s, idx) => {
      map.set(s.id, SCHEDULE_DOT_COLORS[idx % SCHEDULE_DOT_COLORS.length]);
    });
    return map;
  }, [schedules]);

  const sessionsByDate = useMemo(() => {
    const map = new Map<string, ScheduledSessionResponse[]>();
    for (const session of sessions) {
      const list = map.get(session.scheduledDate) ?? [];
      list.push(session);
      map.set(session.scheduledDate, list);
    }
    return map;
  }, [sessions]);

  const conflictCount = useMemo(
    () => sessions.filter((s) => s.hasTimeConflict).length,
    [sessions]
  );

  const monthGrid = useMemo(() => buildMonthGrid(selectedDate), [selectedDate]);

  const weekDates = useMemo(() => {
    const monday = getMondayOfWeek(selectedDate);
    return Array.from({ length: 7 }, (_, i) => addDaysIso(monday, i));
  }, [selectedDate]);

  const periodLabel = useMemo(() => {
    if (viewMode === "month") {
      return monthGrid.label;
    }
    if (viewMode === "week") {
      return `${formatDatePtBr(weekDates[0])} – ${formatDatePtBr(weekDates[6])}`;
    }
    return formatDatePtBr(selectedDate);
  }, [viewMode, monthGrid.label, weekDates, selectedDate]);

  const selectedDaySessions = sessionsByDate.get(selectedDate) ?? [];

  function renderSessionCard(session: ScheduledSessionResponse) {
    const range = formatTimeRange(session.plannedStartAt, session.plannedEndAt);
    const scheduleDot =
      scheduleColorMap.get(session.scheduleId) ?? "bg-primary";
    const isPrincipal = session.block === "PRINCIPAL";
    const canReopen =
      session.status !== "PENDENTE" && session.scheduledDate <= todayIso;

    return (
      <article
        key={session.id}
        className={`rounded-xl border p-3.5 transition-colors ${
          session.hasTimeConflict
            ? "border-error/60 bg-error-container/30"
            : isPrincipal
              ? "pareto-principal-card"
              : "pareto-low-risk-card"
        }`}
      >
        <div className="flex flex-wrap items-start justify-between gap-2">
          <div className="flex flex-wrap items-center gap-2">
            <span className="inline-flex items-center gap-1.5 font-mono text-xs font-medium text-on-surface tabular-nums">
              <Clock className="h-3.5 w-3.5 text-primary" aria-hidden="true" />
              {range.label}
            </span>
            <span className="inline-flex items-center gap-1.5 rounded-full bg-surface-subtle px-2.5 py-0.5 text-[11px] font-medium text-on-surface-subtle">
              <span className={`h-2 w-2 rounded-full ${scheduleDot}`} />
              {session.scheduleName}
            </span>
            <span
              className={`inline-flex items-center rounded-full px-2 py-0.5 text-[11px] font-medium ${statusPillClasses(session.status)}`}
            >
              {statusLabel(session.status)}
            </span>
          </div>

          {session.status === "PENDENTE" ? (
            <div className="flex flex-wrap items-center gap-1.5">
              <button
                type="button"
                onClick={() => onEditSessionPeriod(session)}
                className="inline-flex items-center gap-1 rounded-lg border border-outline bg-surface px-2.5 py-1 text-xs font-medium text-on-surface transition-colors hover:bg-surface-subtle"
              >
                <Pencil className="h-3.5 w-3.5" aria-hidden="true" />
                <span>Ajustar período</span>
              </button>
              {onMissSession ? (
                <button
                  type="button"
                  onClick={() => onMissSession(session)}
                  className="inline-flex items-center gap-1 rounded-lg border border-outline bg-surface px-2.5 py-1 text-xs font-medium text-on-surface-subtle transition-colors hover:bg-surface-subtle hover:text-on-surface"
                >
                  <XCircle className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>Não concluído</span>
                </button>
              ) : null}
              {onDeleteSession ? (
                <button
                  type="button"
                  onClick={() => onDeleteSession(session)}
                  className="inline-flex items-center gap-1 rounded-lg border border-outline bg-surface px-2.5 py-1 text-xs font-medium text-muted transition-colors hover:bg-error-container/40 hover:text-error"
                  title="Excluir slot"
                >
                  <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>Excluir</span>
                </button>
              ) : null}
            </div>
          ) : (
            <div className="flex flex-wrap items-center gap-1.5">
              {canReopen && onReopenSession ? (
                <button
                  type="button"
                  onClick={() => onReopenSession(session)}
                  className="inline-flex items-center gap-1 rounded-lg border border-outline bg-surface px-2.5 py-1 text-xs font-medium text-muted transition-colors hover:bg-surface-subtle hover:text-on-surface"
                  title="Voltar sessão para pendente"
                >
                  <RotateCcw className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>Desfazer</span>
                </button>
              ) : null}
              {onDeleteSession ? (
                <button
                  type="button"
                  onClick={() => onDeleteSession(session)}
                  className="inline-flex items-center gap-1 rounded-lg border border-outline bg-surface px-2.5 py-1 text-xs font-medium text-muted transition-colors hover:bg-error-container/40 hover:text-error"
                  title="Excluir slot"
                >
                  <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>Excluir</span>
                </button>
              ) : null}
            </div>
          )}
        </div>

        <div className="mt-2 flex flex-col gap-1">
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-xs font-medium text-muted">
              {session.subject}
            </span>
            <span
              className={`rounded-full px-2 py-0.5 text-[10px] font-semibold uppercase tracking-wide ${
                isPrincipal
                  ? "bg-primary-container text-primary-on-container"
                  : "bg-surface-subtle text-on-surface-muted"
              }`}
            >
              {isPrincipal ? "Principal 80/20" : "Baixo Risco"}
            </span>
            <span className="font-mono text-[11px] text-muted tabular-nums">
              Ciclo {session.cycleRound}
            </span>
            {session.isReabsorbed ? (
              <span className="inline-flex items-center gap-1 rounded-full bg-warning-container px-2 py-0.5 text-[10px] font-medium text-warning-on-container">
                <Repeat className="h-3 w-3" aria-hidden="true" />
                <span>Reabsorvida</span>
              </span>
            ) : null}
          </div>

          <h4 className="text-sm font-semibold text-on-surface">
            {session.topicTitle}
          </h4>

          <p className="text-xs text-on-surface-subtle">
            {session.recommendedAction}
          </p>
        </div>

        {session.hasTimeConflict && (
          <div
            role="status"
            className="mt-2.5 flex items-center gap-2 rounded-lg border border-error/40 bg-error-container px-2.5 py-1.5 text-xs font-medium text-error-on-container"
          >
            <AlertTriangle
              className="h-3.5 w-3.5 shrink-0"
              aria-hidden="true"
            />
            <span>
              Conflito de horário detectado com{" "}
              {session.conflictingSessionIds.length} outro(s) evento(s). Nenhum
              evento foi sobrescrito — ajuste o período se desejar.
            </span>
          </div>
        )}
      </article>
    );
  }

  return (
    <section
      aria-labelledby="calendar-agenda-heading"
      className="flex min-w-0 flex-col gap-4"
    >
      {/* Top Toolbar */}
      <div className="flex min-w-0 flex-col gap-3 overflow-x-hidden rounded-2xl border border-outline bg-surface p-3.5 sm:p-4">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={onJumpToday}
              className="rounded-full border border-outline bg-surface px-3.5 py-1.5 text-xs font-medium text-on-surface transition-colors hover:bg-surface-subtle"
            >
              Hoje
            </button>
            <div className="inline-flex items-center gap-1 rounded-full border border-outline bg-surface px-2 py-1">
              <button
                type="button"
                onClick={() => onNavigatePeriod(-1)}
                aria-label="Período anterior"
                className="flex h-6 w-6 items-center justify-center rounded-full text-muted transition-colors hover:bg-surface-subtle hover:text-on-surface"
              >
                <ChevronLeft className="h-4 w-4" aria-hidden="true" />
              </button>
              <span
                id="calendar-agenda-heading"
                className="min-w-[140px] px-2 text-center text-xs font-semibold text-on-surface tabular-nums"
              >
                {periodLabel}
              </span>
              <button
                type="button"
                onClick={() => onNavigatePeriod(1)}
                aria-label="Próximo período"
                className="flex h-6 w-6 items-center justify-center rounded-full text-muted transition-colors hover:bg-surface-subtle hover:text-on-surface"
              >
                <ChevronRight className="h-4 w-4" aria-hidden="true" />
              </button>
            </div>
          </div>

          {/* View Mode Segmented Control */}
          <div
            role="tablist"
            aria-label="Modo de visualização do calendário"
            className="inline-flex self-start rounded-lg border border-outline bg-surface-subtle p-0.5 sm:self-auto"
          >
            {(
              [
                { id: "month", label: "Mês" },
                { id: "week", label: "Semana" },
                { id: "day", label: "Dia" },
              ] as const
            ).map((tab) => (
              <button
                key={tab.id}
                type="button"
                role="tab"
                aria-selected={viewMode === tab.id}
                onClick={() => onViewModeChange(tab.id)}
                className={`rounded-md px-3 py-1.5 text-xs font-medium transition-colors ${
                  viewMode === tab.id
                    ? "bg-surface text-on-surface shadow-sm"
                    : "text-muted hover:text-on-surface"
                }`}
              >
                {tab.label}
              </button>
            ))}
          </div>
        </div>

        {/* Schedule Filters */}
        <div className="flex min-w-0 flex-wrap items-center justify-between gap-2 border-t border-outline pt-3">
          <div
            role="group"
            aria-label="Filtrar eventos por cronograma"
            className="flex min-w-0 max-w-full flex-wrap items-center gap-1.5"
          >
            <button
              type="button"
              aria-pressed={filterScheduleId === "ALL"}
              onClick={() => onFilterScheduleChange("ALL")}
              className={`rounded-full px-3 py-1 text-xs font-medium tabular-nums transition-colors ${
                filterScheduleId === "ALL"
                  ? "bg-primary-container text-primary-on-container"
                  : "border border-outline bg-surface text-on-surface-subtle hover:bg-surface-subtle"
              }`}
            >
              Todos ({schedules.length})
            </button>
            {schedules.map((sch) => (
              <button
                key={sch.id}
                type="button"
                aria-pressed={filterScheduleId === sch.id}
                onClick={() => onFilterScheduleChange(sch.id)}
                title={`${sch.name} (${formatDatePtBr(sch.startDate)} – ${formatDatePtBr(sch.endDate)})`}
                className={`inline-flex max-w-full flex-wrap items-center gap-1.5 rounded-full px-3 py-1 text-xs font-medium transition-colors ${
                  filterScheduleId === sch.id
                    ? "bg-primary-container text-primary-on-container"
                    : "border border-outline bg-surface text-on-surface-subtle hover:bg-surface-subtle"
                }`}
              >
                <span
                  className={`h-2 w-2 shrink-0 rounded-full ${scheduleColorMap.get(sch.id) ?? "bg-primary"}`}
                />
                <span className="truncate">{sch.name}</span>
                <span className="font-mono text-[10px] opacity-80 tabular-nums">
                  {formatDatePtBr(sch.startDate)} –{" "}
                  {formatDatePtBr(sch.endDate)}
                </span>
                {sch.status !== "ATIVO" && (
                  <span className="text-[10px] opacity-75">
                    ({sch.status === "PAUSADO" ? "Pausado" : "Arquivado"})
                  </span>
                )}
              </button>
            ))}
          </div>

          <label className="inline-flex cursor-pointer items-center gap-1.5 text-xs text-muted">
            <input
              type="checkbox"
              checked={includePausedSchedules}
              onChange={(e) => onToggleIncludePaused(e.target.checked)}
              className="h-3.5 w-3.5 rounded border-outline text-primary focus:ring-primary"
            />
            <span>Mostrar pausados</span>
          </label>
        </div>
      </div>

      {/* Conflict Alert Banner */}
      {conflictCount > 0 && (
        <div
          role="alert"
          className="flex items-start gap-2.5 rounded-xl border border-error/40 bg-error-container px-4 py-3 text-xs text-error-on-container"
        >
          <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
          <div>
            <p className="font-semibold">
              {conflictCount} evento(s) com sobreposição de horário neste
              período
            </p>
            <p className="mt-0.5 opacity-90">
              Os eventos simultâneos entre cronogramas são preservados
              integralmente. Clique em &ldquo;Ajustar período&rdquo; nos cards
              destacados para resolver conflitos manualmente.
            </p>
          </div>
        </div>
      )}

      {/* Calendar Content */}
      {viewMode === "month" && (
        <div className="flex flex-col gap-4">
          <div className="overflow-hidden rounded-2xl border border-outline bg-surface">
            <div className="grid grid-cols-7 border-b border-outline bg-surface-muted">
              {WEEKDAY_HEADERS.map((wd) => (
                <div
                  key={wd}
                  className="py-2 text-center text-[11px] font-semibold tracking-wide text-muted"
                >
                  {wd}
                </div>
              ))}
            </div>

            <div className="grid grid-cols-7 divide-x divide-y divide-outline tabular-nums">
              {monthGrid.days.map((dateIso) => {
                const dayDate = parseIsoDateUtc(dateIso);
                const dayNumber = dayDate.getUTCDate();
                const inCurrentMonth =
                  dayDate.getUTCMonth() === monthGrid.currentMonthIndex;
                const isToday = dateIso === todayIso;
                const isSelected = dateIso === selectedDate;
                const daySessions = sessionsByDate.get(dateIso) ?? [];
                const hasConflict = daySessions.some((s) => s.hasTimeConflict);

                return (
                  <button
                    key={dateIso}
                    type="button"
                    aria-pressed={isSelected}
                    aria-label={`${formatDatePtBr(dateIso)} — ${daySessions.length} ${daySessions.length === 1 ? "sessão" : "sessões"}${hasConflict ? " (com conflito de horário)" : ""}`}
                    onClick={() => onSelectDate(dateIso)}
                    className={`flex min-h-[68px] flex-col items-start gap-1 p-1.5 text-left transition-colors sm:min-h-[92px] sm:p-2 ${
                      !inCurrentMonth
                        ? "bg-surface-muted/70 text-on-surface-muted"
                        : isToday
                          ? "bg-primary-container/50"
                          : "bg-surface hover:bg-surface-subtle/60"
                    } ${isSelected ? "ring-2 ring-inset ring-primary" : ""}`}
                  >
                    <div className="flex w-full items-center justify-between gap-1">
                      <span
                        className={`inline-flex h-6 w-6 items-center justify-center rounded-full font-mono text-xs ${
                          isToday
                            ? "bg-primary font-semibold text-primary-foreground"
                            : inCurrentMonth
                              ? "text-on-surface"
                              : "text-muted"
                        }`}
                      >
                        {dayNumber}
                      </span>
                      {hasConflict && (
                        <AlertTriangle
                          className="h-3.5 w-3.5 text-error"
                          aria-label="Conflito de horário"
                        />
                      )}
                    </div>

                    {/* Mobile compact status dots */}
                    {daySessions.length > 0 && (
                      <div className="flex flex-wrap gap-1 sm:hidden">
                        {daySessions.slice(0, 4).map((s) => (
                          <span
                            key={s.id}
                            className={`h-2 w-2 rounded-full ${statusDotClass(s)}`}
                          />
                        ))}
                        {daySessions.length > 4 && (
                          <span className="font-mono text-[10px] text-muted">
                            +{daySessions.length - 4}
                          </span>
                        )}
                      </div>
                    )}

                    {/* Desktop/tablet event pills */}
                    <div className="hidden w-full flex-col gap-1 sm:flex">
                      {daySessions.slice(0, 2).map((s) => {
                        const timeLabel = formatTimeRange(
                          s.plannedStartAt,
                          s.plannedEndAt
                        ).label.split(" – ")[0];
                        return (
                          <span
                            key={s.id}
                            className={`truncate rounded px-1.5 py-0.5 text-[11px] font-medium ${
                              s.hasTimeConflict
                                ? "bg-error-container text-error-on-container"
                                : statusPillClasses(s.status)
                            }`}
                            title={`${timeLabel} · ${s.subject} — ${s.topicTitle} (${s.scheduleName})`}
                          >
                            <span className="font-mono">{timeLabel}</span>{" "}
                            {s.subject}
                          </span>
                        );
                      })}
                      {daySessions.length > 2 && (
                        <span className="px-1 font-mono text-[10px] text-muted">
                          +{daySessions.length - 2} evento(s)
                        </span>
                      )}
                    </div>
                  </button>
                );
              })}
            </div>
          </div>

          {/* Selected Day Detailed Agenda below Month Grid */}
          <div className="rounded-2xl border border-outline bg-surface p-4">
            <div className="mb-3 flex items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <CalendarDays className="h-4 w-4 text-primary" />
                <h3 className="text-sm font-semibold text-on-surface">
                  Eventos em {formatDatePtBr(selectedDate)}
                </h3>
              </div>
              <div className="flex items-center gap-2">
                <span className="font-mono text-xs text-muted tabular-nums">
                  {selectedDaySessions.length} sessão(ões)
                </span>
                {onAddForDate ? (
                  <button
                    type="button"
                    onClick={() => onAddForDate(selectedDate)}
                    className="inline-flex items-center gap-1 rounded-lg border border-outline bg-surface px-2.5 py-1 text-xs font-medium text-on-surface transition-colors hover:bg-surface-subtle"
                    title="Criar ou adicionar cronograma a partir desta data"
                  >
                    <Plus className="h-3.5 w-3.5" aria-hidden="true" />
                    <span>Adicionar</span>
                  </button>
                ) : null}
              </div>
            </div>

            {loading ? (
              <p className="py-6 text-center text-xs text-muted">
                Carregando eventos...
              </p>
            ) : selectedDaySessions.length === 0 ? (
              <p className="rounded-xl border border-dashed border-outline py-6 text-center text-xs text-muted">
                Nenhum evento projetado para esta data.
              </p>
            ) : (
              <div className="flex flex-col gap-2.5">
                {selectedDaySessions.map((s) => renderSessionCard(s))}
              </div>
            )}
          </div>
        </div>
      )}

      {viewMode === "week" && (
        <div className="flex flex-col gap-3">
          {loading ? (
            <div className="rounded-2xl border border-outline bg-surface p-8 text-center text-xs text-muted">
              Carregando semana...
            </div>
          ) : (
            weekDates.map((dateIso, idx) => {
              const daySessions = sessionsByDate.get(dateIso) ?? [];
              const isToday = dateIso === todayIso;
              return (
                <div
                  key={dateIso}
                  className={`rounded-2xl border bg-surface p-4 ${
                    isToday ? "border-primary" : "border-outline"
                  }`}
                >
                  <div className="mb-2.5 flex items-center justify-between">
                    <button
                      type="button"
                      onClick={() => {
                        onSelectDate(dateIso);
                        onViewModeChange("day");
                      }}
                      className="inline-flex items-center gap-2 text-left hover:text-primary"
                    >
                      <span className="font-mono text-xs font-semibold text-muted">
                        {WEEKDAY_HEADERS[idx]}
                      </span>
                      <span className="text-sm font-semibold text-on-surface tabular-nums">
                        {formatDatePtBr(dateIso)}
                      </span>
                      {isToday && (
                        <span className="rounded-full bg-primary px-2 py-0.5 text-[10px] font-semibold text-primary-foreground">
                          Hoje
                        </span>
                      )}
                    </button>
                    <span className="font-mono text-xs text-muted tabular-nums">
                      {daySessions.length} evento(s)
                    </span>
                  </div>

                  {daySessions.length === 0 ? (
                    <p className="text-xs text-muted">
                      Dia livre / sem sessões agendadas.
                    </p>
                  ) : (
                    <div className="flex flex-col gap-2.5">
                      {daySessions.map((s) => renderSessionCard(s))}
                    </div>
                  )}
                </div>
              );
            })
          )}
        </div>
      )}

      {viewMode === "day" && (
        <div className="rounded-2xl border border-outline bg-surface p-4">
          <div className="mb-3 flex items-center justify-between">
            <h3 className="text-base font-semibold text-on-surface">
              Agenda de {formatDatePtBr(selectedDate)}
            </h3>
            <div className="flex items-center gap-2">
              <span className="font-mono text-xs text-muted tabular-nums">
                {selectedDaySessions.length} sessão(ões)
              </span>
              {onAddForDate ? (
                <button
                  type="button"
                  onClick={() => onAddForDate(selectedDate)}
                  className="inline-flex items-center gap-1 rounded-lg border border-outline bg-surface px-2.5 py-1 text-xs font-medium text-on-surface transition-colors hover:bg-surface-subtle"
                  title="Criar ou adicionar cronograma a partir desta data"
                >
                  <Plus className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>Adicionar</span>
                </button>
              ) : null}
            </div>
          </div>

          {loading ? (
            <p className="py-8 text-center text-xs text-muted">
              Carregando agenda do dia...
            </p>
          ) : selectedDaySessions.length === 0 ? (
            <div className="rounded-xl border border-dashed border-outline px-4 py-8 text-center">
              <p className="text-sm font-medium text-on-surface">
                Nenhuma sessão agendada para este dia
              </p>
              <p className="mt-1 text-xs text-muted">
                Selecione outra data ou configure um cronograma ativo com este
                dia da semana disponível.
              </p>
            </div>
          ) : (
            <div className="flex flex-col gap-3">
              {selectedDaySessions.map((s) => renderSessionCard(s))}
            </div>
          )}
        </div>
      )}
    </section>
  );
}
