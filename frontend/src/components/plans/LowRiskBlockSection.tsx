"use client";

import {
  Archive,
  ArchiveRestore,
  ArrowDown,
  ArrowRightLeft,
  ArrowUp,
  BookOpen,
  Pencil,
  Plus,
  Trash2,
} from "lucide-react";
import type { StudyTopicResponse, TopicPriority } from "@/lib/api/types";
import { formatIntegerPtBr, formatPercentPtBr } from "@/lib/date/formatters";

const LOW_RISK_PRIORITY_LABELS: Record<TopicPriority, string> = {
  ALTA: "Alta",
  MEDIA: "Média",
  BAIXA: "Baixa",
};

interface LowRiskBlockSectionProps {
  topics: StudyTopicResponse[];
  busyTopicId: string | null;
  onAddTopic: () => void;
  onEditTopic: (topic: StudyTopicResponse) => void;
  onMoveOrder: (topicId: string, direction: "up" | "down") => void;
  onSwitchBlock: (topic: StudyTopicResponse) => void;
  onToggleArchive: (topic: StudyTopicResponse) => void;
  onDeleteTopic: (topic: StudyTopicResponse) => void;
  onPunctualStudy?: (topic: StudyTopicResponse) => void;
}

export function LowRiskBlockSection({
  topics,
  busyTopicId,
  onAddTopic,
  onEditTopic,
  onMoveOrder,
  onSwitchBlock,
  onToggleArchive,
  onDeleteTopic,
  onPunctualStudy,
}: LowRiskBlockSectionProps) {
  return (
    <section
      id="baixo-risco"
      aria-labelledby="sec-low-risk-title"
      className="flex flex-col gap-3 pt-2 border-t border-outline scroll-mt-6"
    >
      <div className="flex items-center justify-between gap-2 flex-wrap">
        <div className="flex items-center gap-2">
          <h2
            id="sec-low-risk-title"
            className="text-base font-medium text-on-surface-subtle"
          >
            Baixo Risco / Consulta Pontual
          </h2>
          <span className="px-2 py-0.5 rounded-full bg-surface-subtle text-muted text-xs tabular-nums">
            {topics.length}
          </span>
        </div>
        <span className="text-xs text-muted">
          Isolado das metas 80/20 e fora do ciclo automático por padrão
        </span>
      </div>

      {topics.length === 0 ? (
        <div className="pareto-low-risk-card rounded-lg px-4 py-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <p className="text-xs text-muted">
            Nenhum assunto acessório cadastrado. Use este bloco para tópicos de
            baixo retorno ou consulta pontual.
          </p>
          <button
            type="button"
            onClick={onAddTopic}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full border border-outline bg-surface text-on-surface-subtle hover:text-on-surface text-xs font-medium shrink-0"
          >
            <Plus className="w-3.5 h-3.5" aria-hidden="true" />
            <span>Adicionar em Baixo Risco</span>
          </button>
        </div>
      ) : (
        <div className="pareto-low-risk-card rounded-lg divide-y divide-outline overflow-hidden">
          {topics.map((topic, index) => {
            const isBusy = busyTopicId === topic.id;

            return (
              <article
                key={topic.id}
                className={`px-4 py-3 flex flex-col sm:flex-row sm:items-center justify-between gap-3 ${
                  topic.archived ? "opacity-60" : ""
                }`}
              >
                <div className="flex items-start gap-2.5 min-w-0 flex-1">
                  <div className="flex flex-col gap-0.5 shrink-0">
                    <button
                      type="button"
                      disabled={index === 0 || isBusy}
                      onClick={() => onMoveOrder(topic.id, "up")}
                      aria-label={`Subir ${topic.title}`}
                      className="p-0.5 rounded text-low-risk hover:text-on-surface disabled:opacity-30 disabled:pointer-events-none"
                    >
                      <ArrowUp className="w-3 h-3" aria-hidden="true" />
                    </button>
                    <button
                      type="button"
                      disabled={index === topics.length - 1 || isBusy}
                      onClick={() => onMoveOrder(topic.id, "down")}
                      aria-label={`Descer ${topic.title}`}
                      className="p-0.5 rounded text-low-risk hover:text-on-surface disabled:opacity-30 disabled:pointer-events-none"
                    >
                      <ArrowDown className="w-3 h-3" aria-hidden="true" />
                    </button>
                  </div>

                  <div className="flex flex-col gap-0.5 min-w-0">
                    <div className="flex items-center gap-2 flex-wrap">
                      <span className="text-[11px] font-medium text-muted">
                        {topic.subject}
                      </span>
                      <span className="text-[11px] text-low-risk">
                        · Prioridade {LOW_RISK_PRIORITY_LABELS[topic.priority]}
                      </span>
                      {topic.archived && (
                        <span className="px-1.5 py-0.5 rounded-full bg-surface-subtle text-muted text-[10px]">
                          Arquivado
                        </span>
                      )}
                    </div>
                    <h3 className="text-sm font-medium text-on-surface-subtle truncate">
                      {topic.title}
                    </h3>
                    <p className="text-xs text-muted line-clamp-1">
                      {topic.recommendedAction}
                    </p>
                  </div>
                </div>

                <div className="flex items-center justify-between sm:justify-end gap-4 shrink-0 pl-6 sm:pl-0">
                  <div className="text-xs tabular-nums text-muted">
                    {formatIntegerPtBr(topic.questionsDone)} /{" "}
                    {formatIntegerPtBr(topic.questionGoal)} q
                    {topic.hasAnsweredQuestions && (
                      <span className="ml-2 font-medium text-on-surface-subtle">
                        ({formatPercentPtBr(topic.accuracyPercent)})
                      </span>
                    )}
                  </div>

                  <div className="flex items-center gap-0.5">
                    {onPunctualStudy && !topic.archived ? (
                      <button
                        type="button"
                        disabled={isBusy}
                        onClick={() => onPunctualStudy(topic)}
                        title="Registrar consulta pontual"
                        aria-label={`Registrar consulta pontual em ${topic.title}`}
                        className="inline-flex items-center gap-1 px-2.5 py-1 mr-1 rounded-full border border-outline bg-surface text-on-surface-subtle hover:text-primary hover:border-primary/40 hover:bg-primary-container/50 text-xs font-medium transition-colors disabled:opacity-40"
                      >
                        <BookOpen className="w-3.5 h-3.5" aria-hidden="true" />
                        <span>Consulta</span>
                      </button>
                    ) : null}
                    <button
                      type="button"
                      disabled={isBusy}
                      onClick={() => onEditTopic(topic)}
                      title="Editar tópico"
                      aria-label={`Editar ${topic.title}`}
                      className="p-1.5 rounded text-muted hover:text-on-surface hover:bg-surface-subtle"
                    >
                      <Pencil className="w-3.5 h-3.5" aria-hidden="true" />
                    </button>
                    <button
                      type="button"
                      disabled={isBusy}
                      onClick={() => onSwitchBlock(topic)}
                      title="Promover para Bloco Principal (80/20)"
                      aria-label={`Promover ${topic.title} para Bloco Principal`}
                      className="p-1.5 rounded text-muted hover:text-primary hover:bg-primary-container"
                    >
                      <ArrowRightLeft
                        className="w-3.5 h-3.5"
                        aria-hidden="true"
                      />
                    </button>
                    <button
                      type="button"
                      disabled={isBusy}
                      onClick={() => onToggleArchive(topic)}
                      title={topic.archived ? "Desarquivar" : "Arquivar"}
                      aria-label={
                        topic.archived
                          ? `Desarquivar ${topic.title}`
                          : `Arquivar ${topic.title}`
                      }
                      className="p-1.5 rounded text-muted hover:text-on-surface hover:bg-surface-subtle"
                    >
                      {topic.archived ? (
                        <ArchiveRestore
                          className="w-3.5 h-3.5"
                          aria-hidden="true"
                        />
                      ) : (
                        <Archive className="w-3.5 h-3.5" aria-hidden="true" />
                      )}
                    </button>
                    <button
                      type="button"
                      disabled={isBusy}
                      onClick={() => onDeleteTopic(topic)}
                      title="Excluir tópico"
                      aria-label={`Excluir ${topic.title}`}
                      className="p-1.5 rounded text-muted hover:text-error hover:bg-error-container"
                    >
                      <Trash2 className="w-3.5 h-3.5" aria-hidden="true" />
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
