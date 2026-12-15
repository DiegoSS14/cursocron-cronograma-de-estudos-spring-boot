"use client";

import { AlertCircle, CheckCircle2, Clock, XCircle } from "lucide-react";
import type { ScheduledSessionResponse } from "@/lib/api/types";
import { formatDatePtBr, formatTimeRange } from "@/lib/date/formatters";

interface OverdueSessionsBannerProps {
  sessions: ScheduledSessionResponse[];
  timezone?: string;
  onCompleteSession?: (session: ScheduledSessionResponse) => void;
  onMissSession?: (session: ScheduledSessionResponse) => void;
}

export function OverdueSessionsBanner({
  sessions,
  timezone,
  onCompleteSession,
  onMissSession,
}: OverdueSessionsBannerProps) {
  if (sessions.length === 0) {
    return null;
  }

  return (
    <section
      aria-label="Pendências de datas anteriores"
      className="rounded-xl border border-warning/40 bg-warning-container/60 p-4 flex flex-col gap-3"
    >
      <header className="flex flex-wrap items-start justify-between gap-2">
        <div className="flex items-start gap-2.5">
          <AlertCircle
            className="w-5 h-5 text-warning-on-container shrink-0 mt-0.5"
            aria-hidden="true"
          />
          <div className="flex flex-col gap-0.5">
            <h2 className="text-sm font-semibold text-warning-on-container tabular-nums">
              Pendências de datas anteriores ({sessions.length})
            </h2>
            <p className="text-xs text-warning-on-container/90">
              Sessões pendentes nunca são descartadas automaticamente. Resolva
              cada item com check-in retroativo ou escolha uma estratégia de
              reagendamento.
            </p>
          </div>
        </div>
      </header>

      <ul className="flex flex-col gap-2">
        {sessions.map((session) => {
          const timeRange = formatTimeRange(
            session.plannedStartAt,
            session.plannedEndAt,
            timezone
          );

          return (
            <li
              key={session.id}
              className="rounded-lg bg-surface border border-outline p-3 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
            >
              <div className="flex flex-col gap-1 min-w-0">
                <div className="flex flex-wrap items-center gap-2 text-xs">
                  <span className="font-mono font-medium text-warning-on-container bg-warning-container px-2 py-0.5 rounded-full tabular-nums">
                    {formatDatePtBr(session.scheduledDate, timezone)}
                  </span>
                  <span className="inline-flex items-center gap-1 font-mono text-muted tabular-nums">
                    <Clock className="w-3 h-3" aria-hidden="true" />
                    {timeRange.label}
                  </span>
                  <span className="text-muted">· {session.scheduleName}</span>
                </div>
                <p className="text-sm font-semibold text-on-surface truncate">
                  {session.subject}: {session.topicTitle}
                </p>
              </div>

              <div className="flex items-center gap-2 shrink-0">
                <button
                  type="button"
                  onClick={() => onCompleteSession?.(session)}
                  className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-primary text-primary-foreground text-xs font-medium hover:opacity-90 transition-opacity duration-100"
                >
                  <CheckCircle2 className="w-3.5 h-3.5" aria-hidden="true" />
                  <span>Concluir</span>
                </button>
                <button
                  type="button"
                  onClick={() => onMissSession?.(session)}
                  className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full border border-outline bg-surface text-on-surface-subtle hover:bg-surface-subtle text-xs font-medium transition-colors duration-100"
                >
                  <XCircle className="w-3.5 h-3.5" aria-hidden="true" />
                  <span>Tratar</span>
                </button>
              </div>
            </li>
          );
        })}
      </ul>
    </section>
  );
}
