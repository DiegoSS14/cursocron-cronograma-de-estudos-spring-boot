"use client";

import {
  AlertTriangle,
  CalendarClock,
  CheckCircle2,
  Clock,
  History,
  Repeat,
  RotateCcw,
  Target,
  Trash2,
  XCircle,
} from "lucide-react";
import type {
  ExecutionLogResponse,
  ScheduledSessionResponse,
  TopicPriority,
  TopicStatus,
} from "@/lib/api/types";
import {
  formatDatePtBr,
  formatIntegerPtBr,
  formatPercentPtBr,
  formatTimeRange,
} from "@/lib/date/formatters";

interface SessionEventCardProps {
  session: ScheduledSessionResponse;
  timezone?: string;
  isHero?: boolean;
  onCompleteClick?: (session: ScheduledSessionResponse) => void;
  onMissClick?: (session: ScheduledSessionResponse) => void;
  onReopenClick?: (session: ScheduledSessionResponse) => void;
  onDeleteClick?: (session: ScheduledSessionResponse) => void;
}

const PRIORITY_STYLES: Record<
  TopicPriority,
  { label: string; className: string }
> = {
  ALTA: {
    label: "Prioridade Alta",
    className: "bg-primary-container text-primary-on-container",
  },
  MEDIA: {
    label: "Prioridade Média",
    className: "bg-warning-container text-warning-on-container",
  },
  BAIXA: {
    label: "Prioridade Baixa",
    className: "bg-surface-subtle text-on-surface-subtle",
  },
};

const TOPIC_STATUS_STYLES: Record<
  TopicStatus,
  { label: string; className: string }
> = {
  NAO_INICIADO: {
    label: "Não iniciado",
    className: "bg-surface-subtle text-on-surface-subtle",
  },
  EM_ANDAMENTO: {
    label: "Em andamento",
    className: "bg-warning-container text-warning-on-container",
  },
  DOMINADO: {
    label: "Dominado",
    className: "bg-success-container text-success-on-container",
  },
};

function formatExecutionTime(iso: string, timezone?: string): string {
  try {
    return new Intl.DateTimeFormat("pt-BR", {
      hour: "2-digit",
      minute: "2-digit",
      hour12: false,
      timeZone: timezone,
    }).format(new Date(iso));
  } catch {
    return "";
  }
}

function RecentExecutionsList({
  executions,
  timezone,
}: {
  executions: ExecutionLogResponse[];
  timezone?: string;
}) {
  if (executions.length === 0) {
    return null;
  }

  return (
    <div className="border-t border-outline pt-3 flex flex-col gap-2">
      <div className="flex items-center gap-1.5 text-xs font-medium text-muted">
        <History className="w-3.5 h-3.5" aria-hidden="true" />
        <span>Execuções recentes deste tópico</span>
      </div>
      <ul className="flex flex-col gap-1.5">
        {executions.slice(0, 3).map((exec) => {
          const isDone = exec.outcome === "CONCLUIDO";
          const dateLabel = formatDatePtBr(exec.recordedAt, timezone);
          const timeLabel = formatExecutionTime(exec.recordedAt, timezone);

          return (
            <li
              key={exec.id}
              className="flex flex-wrap items-center justify-between gap-2 text-xs bg-surface-subtle/70 rounded-md px-2.5 py-1.5"
            >
              <div className="flex items-center gap-2 min-w-0">
                {isDone ? (
                  <CheckCircle2
                    className="w-3.5 h-3.5 text-success shrink-0"
                    aria-hidden="true"
                  />
                ) : (
                  <XCircle
                    className="w-3.5 h-3.5 text-warning shrink-0"
                    aria-hidden="true"
                  />
                )}
                <span className="font-medium text-on-surface">
                  {isDone ? "Concluído" : "Não concluído"}
                </span>
                <span className="text-muted tabular-nums">
                  {dateLabel}
                  {timeLabel ? ` · ${timeLabel}` : ""}
                </span>
              </div>
              <span className="font-mono text-[11px] text-on-surface-subtle tabular-nums">
                {isDone
                  ? exec.questionsDone > 0
                    ? `${formatIntegerPtBr(exec.questionsCorrect)}/${formatIntegerPtBr(exec.questionsDone)} acertos`
                    : "Teoria / revisão (0 q.)"
                  : "0 questões"}
              </span>
            </li>
          );
        })}
      </ul>
    </div>
  );
}

export function SessionEventCard({
  session,
  timezone,
  isHero = false,
  onCompleteClick,
  onMissClick,
  onReopenClick,
  onDeleteClick,
}: SessionEventCardProps) {
  const timeRange = formatTimeRange(
    session.plannedStartAt,
    session.plannedEndAt,
    timezone
  );
  const priorityStyle = PRIORITY_STYLES[session.priority];
  const topicStatusStyle = TOPIC_STATUS_STYLES[session.topicStatus];
  const isPrincipal = session.block === "PRINCIPAL";
  const isPending = session.status === "PENDENTE";
  const isCompleted = session.status === "CONCLUIDO";

  const accuracyLabel =
    session.topicQuestionsDone > 0
      ? `${formatPercentPtBr(session.topicAccuracyPercent)} acertos`
      : "Sem questões ainda";

  const frameClass = isPrincipal
    ? isHero
      ? "pareto-principal-card"
      : "bg-surface border border-outline border-l-[3px] border-l-primary shadow-sm"
    : "pareto-low-risk-card";

  return (
    <article
      className={`${frameClass} rounded-xl p-4 sm:p-5 flex flex-col gap-4 transition-colors duration-100`}
    >
      {/* Top Meta Strip: Time Range, Schedule Name, Cycle Round, Reabsorbed */}
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex flex-wrap items-center gap-2">
          <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-surface-subtle text-on-surface text-xs font-mono font-medium tabular-nums">
            <Clock className="w-3.5 h-3.5 text-primary" aria-hidden="true" />
            <span>{timeRange.label}</span>
          </span>

          <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full bg-surface-subtle text-on-surface-subtle text-xs font-medium">
            <CalendarClock className="w-3.5 h-3.5" aria-hidden="true" />
            <span>{session.scheduleName}</span>
          </span>

          <span className="font-mono text-xs text-muted tabular-nums">
            Ciclo {session.cycleRound}
          </span>

          {session.isReabsorbed ? (
            <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-warning-container text-warning-on-container text-[11px] font-medium">
              <Repeat className="w-3 h-3" aria-hidden="true" />
              <span>Reabsorvida</span>
            </span>
          ) : null}
        </div>

        <span
          role="status"
          className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium shrink-0 ${priorityStyle.className}`}
        >
          {priorityStyle.label}
        </span>
      </div>

      {/* Time Conflict Alert */}
      {session.hasTimeConflict ? (
        <div
          role="alert"
          className="flex items-center gap-2 px-3 py-2 rounded-lg bg-warning-container text-warning-on-container border border-warning/30 text-xs font-medium"
        >
          <AlertTriangle className="w-4 h-4 shrink-0" aria-hidden="true" />
          <span>
            Conflito de horário com outra sessão agendada. Ajuste o período no
            calendário se necessário.
          </span>
        </div>
      ) : null}

      {/* Subject, Block & Topic Headline */}
      <header className="flex flex-col gap-1.5">
        <div className="flex flex-wrap items-center gap-1.5 text-xs">
          <span
            className={`font-semibold ${
              isPrincipal ? "text-primary" : "text-low-risk"
            }`}
          >
            {session.subject}
          </span>
          <span className="text-muted" aria-hidden="true">
            ·
          </span>
          <span className="text-muted">
            {isPrincipal
              ? "Bloco Principal (80/20)"
              : "Baixo Risco / Consulta Pontual"}
          </span>
        </div>

        <h2 className="text-base sm:text-lg font-semibold tracking-tight text-on-surface text-balance">
          {session.topicTitle}
        </h2>

        <div className="flex flex-wrap items-center gap-2 pt-0.5">
          <span className="text-sm font-medium text-on-surface-subtle tabular-nums">
            {formatIntegerPtBr(session.topicQuestionsDone)}/
            {formatIntegerPtBr(session.questionGoal)} questões · {accuracyLabel}
          </span>
          <span
            role="status"
            className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${topicStatusStyle.className}`}
          >
            {topicStatusStyle.label}
          </span>
        </div>
      </header>

      {/* Recommended Action Callout */}
      <div className="bg-surface-subtle border border-outline rounded-lg p-3.5 flex items-start gap-3">
        <span className="w-8 h-8 rounded-full bg-primary-container text-primary-on-container flex items-center justify-center shrink-0">
          <Target className="w-4 h-4" aria-hidden="true" />
        </span>
        <div className="flex flex-col gap-0.5 min-w-0">
          <span className="text-xs font-medium text-on-surface-subtle">
            Ação Recomendada
          </span>
          <p className="text-sm text-on-surface text-pretty">
            {session.recommendedAction}
          </p>
        </div>
      </div>

      {/* Recent Executions Summary */}
      <RecentExecutionsList
        executions={session.recentExecutions ?? []}
        timezone={timezone}
      />

      {/* Footer Actions / Terminal Status */}
      {isPending ? (
        <footer className="flex flex-col sm:flex-row sm:items-center gap-2.5 pt-1">
          <button
            type="button"
            onClick={() => onCompleteClick?.(session)}
            className="inline-flex items-center justify-center gap-2 px-5 py-2.5 rounded-full bg-primary text-primary-foreground text-sm font-medium hover:opacity-90 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary focus-visible:ring-offset-2 transition-opacity duration-100"
          >
            <CheckCircle2 className="w-4 h-4" aria-hidden="true" />
            <span>Concluir Sessão</span>
          </button>

          <button
            type="button"
            onClick={() => onMissClick?.(session)}
            className="inline-flex items-center justify-center gap-2 px-4 py-2.5 rounded-full text-muted hover:text-on-surface hover:bg-surface-subtle text-sm font-medium transition-colors duration-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
          >
            <XCircle className="w-4 h-4" aria-hidden="true" />
            <span>Não consegui estudar</span>
          </button>

          {onDeleteClick ? (
            <button
              type="button"
              onClick={() => onDeleteClick(session)}
              className="inline-flex items-center justify-center gap-1.5 px-3 py-2 rounded-full text-muted hover:text-error hover:bg-error-container/40 text-xs font-medium transition-colors duration-100 sm:ml-auto focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-error"
              title="Excluir slot"
            >
              <Trash2 className="w-3.5 h-3.5" aria-hidden="true" />
              <span>Excluir</span>
            </button>
          ) : null}
        </footer>
      ) : (
        <footer className="flex flex-wrap items-center justify-between gap-2 pt-1">
          <span
            role="status"
            className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-medium ${
              isCompleted
                ? "bg-success-container text-success-on-container"
                : "bg-warning-container text-warning-on-container"
            }`}
          >
            {isCompleted ? (
              <CheckCircle2 className="w-3.5 h-3.5" aria-hidden="true" />
            ) : (
              <XCircle className="w-3.5 h-3.5" aria-hidden="true" />
            )}
            <span>
              {isCompleted
                ? "Sessão concluída (registrada no histórico)"
                : "Sessão encerrada como não concluída"}
            </span>
          </span>

          <div className="flex items-center gap-1.5">
            {onReopenClick ? (
              <button
                type="button"
                onClick={() => onReopenClick(session)}
                className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full border border-outline bg-surface text-xs font-medium text-muted hover:text-on-surface hover:bg-surface-subtle transition-colors duration-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
                title="Voltar sessão para pendente"
              >
                <RotateCcw className="w-3.5 h-3.5" aria-hidden="true" />
                <span>Desfazer</span>
              </button>
            ) : null}

            {onDeleteClick ? (
              <button
                type="button"
                onClick={() => onDeleteClick(session)}
                className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full border border-outline bg-surface text-xs font-medium text-muted hover:text-error hover:bg-error-container/40 transition-colors duration-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-error"
                title="Excluir slot"
              >
                <Trash2 className="w-3.5 h-3.5" aria-hidden="true" />
                <span>Excluir</span>
              </button>
            ) : null}
          </div>
        </footer>
      )}
    </article>
  );
}
