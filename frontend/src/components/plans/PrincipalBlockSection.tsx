"use client";

import {
  Archive,
  ArchiveRestore,
  ArrowDown,
  ArrowRightLeft,
  ArrowUp,
  Pencil,
  Plus,
  Trash2,
} from "lucide-react";
import type {
  StudyTopicResponse,
  TopicPriority,
  TopicStatus,
} from "@/lib/api/types";
import { formatIntegerPtBr, formatPercentPtBr } from "@/lib/date/formatters";

interface PrincipalBlockSectionProps {
  topics: StudyTopicResponse[];
  busyTopicId: string | null;
  onAddTopic: () => void;
  onEditTopic: (topic: StudyTopicResponse) => void;
  onMoveOrder: (topicId: string, direction: "up" | "down") => void;
  onSwitchBlock: (topic: StudyTopicResponse) => void;
  onToggleArchive: (topic: StudyTopicResponse) => void;
  onDeleteTopic: (topic: StudyTopicResponse) => void;
}

const PRIORITY_STYLES: Record<
  TopicPriority,
  { label: string; className: string }
> = {
  ALTA: {
    label: "Alta",
    className: "bg-primary-container text-primary-on-container",
  },
  MEDIA: {
    label: "Média",
    className: "bg-warning-container text-warning-on-container",
  },
  BAIXA: {
    label: "Baixa",
    className: "bg-surface-subtle text-on-surface-subtle",
  },
};

const STATUS_STYLES: Record<TopicStatus, { label: string; className: string }> =
  {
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

export function PrincipalBlockSection({
  topics,
  busyTopicId,
  onAddTopic,
  onEditTopic,
  onMoveOrder,
  onSwitchBlock,
  onToggleArchive,
  onDeleteTopic,
}: PrincipalBlockSectionProps) {
  return (
    <section
      aria-labelledby="sec-principal-title"
      className="flex flex-col gap-3"
    >
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-center gap-2.5 flex-wrap">
          <h2
            id="sec-principal-title"
            className="text-lg font-semibold tracking-tight text-on-surface"
          >
            Bloco Principal (Pareto 80/20)
          </h2>
          <span className="px-2.5 py-0.5 rounded-full bg-primary-container text-primary-on-container text-xs font-medium tabular-nums">
            {topics.length} {topics.length === 1 ? "tópico" : "tópicos"}
          </span>
        </div>
        <span className="text-xs font-medium text-primary hidden sm:inline">
          80% do peso da prova · Foco do ciclo
        </span>
      </div>

      {topics.length === 0 ? (
        <div className="pareto-principal-card rounded-lg p-6 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
          <div className="flex flex-col gap-1">
            <p className="text-sm font-medium text-on-surface">
              Nenhum tópico no Bloco Principal ainda
            </p>
            <p className="text-xs text-muted">
              Cadastre os assuntos de maior impacto na pontuação da prova para
              alimentar seu ciclo rotativo.
            </p>
          </div>
          <button
            type="button"
            onClick={onAddTopic}
            className="inline-flex items-center justify-center gap-1.5 px-4 py-2 rounded-full bg-primary text-primary-foreground text-sm font-medium hover:opacity-90 transition-opacity shrink-0"
          >
            <Plus className="w-4 h-4" aria-hidden="true" />
            <span>Adicionar ao Bloco Principal</span>
          </button>
        </div>
      ) : (
        <div className="pareto-principal-card rounded-xl divide-y divide-outline overflow-hidden">
          {topics.map((topic, index) => {
            const priorityBadge = PRIORITY_STYLES[topic.priority];
            const statusBadge = STATUS_STYLES[topic.status];
            const progressRatio =
              topic.questionGoal > 0
                ? Math.min(
                    100,
                    Math.round((topic.questionsDone / topic.questionGoal) * 100)
                  )
                : 0;
            const isBusy = busyTopicId === topic.id;

            return (
              <article
                key={topic.id}
                className={`p-4 flex flex-col lg:flex-row lg:items-center gap-4 transition-colors duration-100 hover:bg-surface-muted ${
                  topic.archived ? "opacity-65" : ""
                }`}
              >
                <div className="flex items-start gap-3 flex-1 min-w-0">
                  <div className="flex flex-col gap-0.5 pt-0.5 shrink-0">
                    <button
                      type="button"
                      disabled={index === 0 || isBusy}
                      onClick={() => onMoveOrder(topic.id, "up")}
                      aria-label={`Subir ${topic.title}`}
                      className="p-1 rounded text-muted hover:text-on-surface hover:bg-surface-subtle disabled:opacity-30 disabled:pointer-events-none"
                    >
                      <ArrowUp className="w-3.5 h-3.5" aria-hidden="true" />
                    </button>
                    <button
                      type="button"
                      disabled={index === topics.length - 1 || isBusy}
                      onClick={() => onMoveOrder(topic.id, "down")}
                      aria-label={`Descer ${topic.title}`}
                      className="p-1 rounded text-muted hover:text-on-surface hover:bg-surface-subtle disabled:opacity-30 disabled:pointer-events-none"
                    >
                      <ArrowDown className="w-3.5 h-3.5" aria-hidden="true" />
                    </button>
                  </div>

                  <div className="flex flex-col gap-1 min-w-0 flex-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="text-xs font-medium text-primary">
                        {topic.subject}
                      </span>
                      <span
                        className={`px-2 py-0.5 rounded-full text-[11px] font-semibold ${priorityBadge.className}`}
                      >
                        {priorityBadge.label}
                      </span>
                      <span
                        className={`px-2 py-0.5 rounded-full text-[11px] font-medium ${statusBadge.className}`}
                      >
                        {statusBadge.label}
                      </span>
                      {topic.archived && (
                        <span className="px-2 py-0.5 rounded-full bg-surface-subtle text-muted text-[11px] font-medium">
                          Arquivado
                        </span>
                      )}
                    </div>

                    <h3 className="text-[15px] font-semibold text-on-surface leading-snug">
                      {topic.title}
                    </h3>
                    <p className="text-xs text-muted leading-relaxed">
                      {topic.recommendedAction}
                    </p>
                  </div>
                </div>

                <div className="flex flex-wrap items-center justify-between lg:justify-end gap-4 shrink-0 pl-8 lg:pl-0">
                  <div className="flex flex-col gap-1 w-36">
                    <div className="flex justify-between text-xs tabular-nums">
                      <span className="font-medium text-on-surface">
                        {formatIntegerPtBr(topic.questionsDone)} /{" "}
                        {formatIntegerPtBr(topic.questionGoal)}
                      </span>
                      <span className="text-muted">{progressRatio}%</span>
                    </div>
                    <div
                      role="progressbar"
                      aria-label={`Progresso de questões de ${topic.title}`}
                      aria-valuenow={progressRatio}
                      aria-valuemin={0}
                      aria-valuemax={100}
                      className="w-full h-1.5 rounded-full bg-surface-subtle overflow-hidden"
                    >
                      <div
                        className="h-full bg-primary rounded-full transition-all duration-200"
                        style={{ width: `${progressRatio}%` }}
                      />
                    </div>
                  </div>

                  <div className="text-right w-16 tabular-nums">
                    <span className="block text-[11px] text-muted">
                      Acertos
                    </span>
                    <span className="text-sm font-semibold text-on-surface">
                      {topic.hasAnsweredQuestions
                        ? formatPercentPtBr(topic.accuracyPercent)
                        : "—"}
                    </span>
                  </div>

                  <div className="flex items-center gap-1">
                    <button
                      type="button"
                      disabled={isBusy}
                      onClick={() => onEditTopic(topic)}
                      title="Editar tópico"
                      aria-label={`Editar ${topic.title}`}
                      className="p-2 rounded text-muted hover:text-on-surface hover:bg-surface-subtle transition-colors"
                    >
                      <Pencil className="w-4 h-4" aria-hidden="true" />
                    </button>
                    <button
                      type="button"
                      disabled={isBusy}
                      onClick={() => onSwitchBlock(topic)}
                      title="Mover para Baixo Risco"
                      aria-label={`Mover ${topic.title} para Baixo Risco`}
                      className="p-2 rounded text-muted hover:text-on-surface hover:bg-surface-subtle transition-colors"
                    >
                      <ArrowRightLeft className="w-4 h-4" aria-hidden="true" />
                    </button>
                    <button
                      type="button"
                      disabled={isBusy}
                      onClick={() => onToggleArchive(topic)}
                      title={
                        topic.archived
                          ? "Desarquivar tópico"
                          : "Arquivar tópico"
                      }
                      aria-label={
                        topic.archived
                          ? `Desarquivar ${topic.title}`
                          : `Arquivar ${topic.title}`
                      }
                      className="p-2 rounded text-muted hover:text-on-surface hover:bg-surface-subtle transition-colors"
                    >
                      {topic.archived ? (
                        <ArchiveRestore
                          className="w-4 h-4"
                          aria-hidden="true"
                        />
                      ) : (
                        <Archive className="w-4 h-4" aria-hidden="true" />
                      )}
                    </button>
                    <button
                      type="button"
                      disabled={isBusy}
                      onClick={() => onDeleteTopic(topic)}
                      title="Excluir tópico"
                      aria-label={`Excluir ${topic.title}`}
                      className="p-2 rounded text-muted hover:text-error hover:bg-error-container transition-colors"
                    >
                      <Trash2 className="w-4 h-4" aria-hidden="true" />
                    </button>
                  </div>
                </div>
              </article>
            );
          })}
        </div>
      )}
    </section>
  );
}
