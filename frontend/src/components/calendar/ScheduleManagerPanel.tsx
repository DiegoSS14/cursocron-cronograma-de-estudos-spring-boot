"use client";

import { useEffect, useMemo, useState } from "react";
import {
  AlertTriangle,
  Archive,
  ArrowDown,
  ArrowUp,
  CalendarOff,
  Check,
  CopyPlus,
  Pause,
  Pencil,
  Play,
  Plus,
  RefreshCw,
  Trash2,
  X,
} from "lucide-react";
import type {
  CalendarExceptionDto,
  CalendarExceptionType,
  CreateScheduleRequest,
  CyclicScheduleDetailResponse,
  CyclicScheduleResponse,
  DayOfWeekIso,
  SlotWindowDto,
  StudyPlanDetailResponse,
  StudyPlanSummaryResponse,
  StudyTopicResponse,
  UpdateScheduleRequest,
} from "@/lib/api/types";
import {
  formatDatePtBr,
  getLocalReferenceDate,
  getLocalTimezone,
} from "@/lib/date/formatters";
import { scheduleFormSchema } from "@/lib/validation/scheduleSchemas";

interface ScheduleManagerPanelProps {
  plans: StudyPlanSummaryResponse[];
  planDetailsById: Record<string, StudyPlanDetailResponse>;
  onEnsurePlanDetail: (
    planId: string
  ) => Promise<StudyPlanDetailResponse | null>;
  schedules: CyclicScheduleResponse[];
  selectedScheduleDetail: CyclicScheduleDetailResponse | null;
  selectedScheduleId: string | null;
  onSelectSchedule: (scheduleId: string) => void;
  onCreateSchedule: (payload: CreateScheduleRequest) => Promise<void>;
  onUpdateSchedule: (
    scheduleId: string,
    payload: UpdateScheduleRequest
  ) => Promise<void>;
  onChangeStatus: (
    scheduleId: string,
    status: "ATIVO" | "PAUSADO" | "ARQUIVADO"
  ) => Promise<void>;
  onDeleteSchedule: (schedule: CyclicScheduleResponse) => Promise<void>;
  busyScheduleId: string | null;
}

const DAYS_OF_WEEK: { id: DayOfWeekIso; short: string; label: string }[] = [
  { id: "MONDAY", short: "SEG", label: "Segunda" },
  { id: "TUESDAY", short: "TER", label: "Terça" },
  { id: "WEDNESDAY", short: "QUA", label: "Quarta" },
  { id: "THURSDAY", short: "QUI", label: "Quinta" },
  { id: "FRIDAY", short: "SEX", label: "Sexta" },
  { id: "SATURDAY", short: "SÁB", label: "Sábado" },
  { id: "SUNDAY", short: "DOM", label: "Domingo" },
];

const DEFAULT_DAYS: DayOfWeekIso[] = [
  "MONDAY",
  "TUESDAY",
  "WEDNESDAY",
  "THURSDAY",
  "FRIDAY",
];

function defaultWindowForIndex(slotIndex: number): SlotWindowDto {
  const startHour = Math.min(7 + slotIndex * 2, 22);
  const endHour = Math.min(startHour + 1, 23);
  return {
    slotIndex,
    startTime: `${String(startHour).padStart(2, "0")}:00`,
    endTime: `${String(endHour).padStart(2, "0")}:30`,
    crossesMidnight: false,
  };
}

function statusBadge(status: CyclicScheduleResponse["status"]) {
  if (status === "ATIVO") {
    return (
      <span className="rounded-full bg-success-container px-2 py-0.5 text-[11px] font-medium text-success-on-container">
        Ativo
      </span>
    );
  }
  if (status === "PAUSADO") {
    return (
      <span className="rounded-full bg-warning-container px-2 py-0.5 text-[11px] font-medium text-warning-on-container">
        Pausado
      </span>
    );
  }
  return (
    <span className="rounded-full bg-surface-subtle px-2 py-0.5 text-[11px] font-medium text-muted">
      Arquivado
    </span>
  );
}

export function ScheduleManagerPanel({
  plans,
  planDetailsById,
  onEnsurePlanDetail,
  schedules,
  selectedScheduleDetail,
  selectedScheduleId,
  onSelectSchedule,
  onCreateSchedule,
  onUpdateSchedule,
  onChangeStatus,
  onDeleteSchedule,
  busyScheduleId,
}: ScheduleManagerPanelProps) {
  const [dialogOpen, setDialogOpen] = useState(false);
  const [dialogMode, setDialogMode] = useState<"create" | "edit">("create");
  const [editingScheduleId, setEditingScheduleId] = useState<string | null>(
    null
  );

  // Form state
  const [planId, setPlanId] = useState("");
  const [name, setName] = useState("");
  const [startDate, setStartDate] = useState(getLocalReferenceDate());
  const [timezone, setTimezone] = useState(getLocalTimezone());
  const [availableDaysOfWeek, setAvailableDaysOfWeek] =
    useState<DayOfWeekIso[]>(DEFAULT_DAYS);
  const [slotsPerDay, setSlotsPerDay] = useState(1);
  const [slotWindows, setSlotWindows] = useState<SlotWindowDto[]>([
    {
      slotIndex: 0,
      startTime: "19:00",
      endTime: "20:30",
      crossesMidnight: false,
    },
  ]);
  const [cycleTopicIds, setCycleTopicIds] = useState<string[]>([]);
  const [calendarExceptions, setCalendarExceptions] = useState<
    CalendarExceptionDto[]
  >([]);
  const [projectionHorizonDays, setProjectionHorizonDays] = useState(28);

  // Exception mini-form
  const [newExDate, setNewExDate] = useState(getLocalReferenceDate());
  const [newExType, setNewExType] = useState<CalendarExceptionType>("BLOCKED");
  const [newExReason, setNewExReason] = useState("");

  // Optional low-risk inclusion toggle
  const [showLowRiskPicker, setShowLowRiskPicker] = useState(false);

  const [submitting, setSubmitting] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  const activePlans = useMemo(
    () => plans.filter((p) => p.status === "ATIVO"),
    [plans]
  );

  const currentPlanDetail = planId ? (planDetailsById[planId] ?? null) : null;

  const topicMap = useMemo(() => {
    const map = new Map<string, StudyTopicResponse>();
    if (!currentPlanDetail) return map;
    for (const t of currentPlanDetail.principalTopics) map.set(t.id, t);
    for (const t of currentPlanDetail.lowRiskTopics) map.set(t.id, t);
    return map;
  }, [currentPlanDetail]);

  const eligiblePrincipalTopics = useMemo(
    () =>
      (currentPlanDetail?.principalTopics ?? []).filter(
        (t) => !t.archived && t.status !== "DOMINADO"
      ),
    [currentPlanDetail]
  );

  const eligibleLowRiskTopics = useMemo(
    () =>
      (currentPlanDetail?.lowRiskTopics ?? []).filter(
        (t) => !t.archived && t.status !== "DOMINADO"
      ),
    [currentPlanDetail]
  );

  // Keep slotWindows aligned with slotsPerDay
  useEffect(() => {
    setSlotWindows((prev) => {
      if (prev.length === slotsPerDay) return prev;
      if (prev.length > slotsPerDay) return prev.slice(0, slotsPerDay);
      const next = [...prev];
      for (let i = prev.length; i < slotsPerDay; i++) {
        next.push(defaultWindowForIndex(i));
      }
      return next;
    });
  }, [slotsPerDay]);

  // Close create/edit modal with Escape
  useEffect(() => {
    if (!dialogOpen) return;
    function onKeyDown(event: KeyboardEvent) {
      if (event.key === "Escape" && !submitting) {
        setDialogOpen(false);
      }
    }
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [dialogOpen, submitting]);

  async function openCreateModal() {
    const defaultPlan = activePlans[0] ?? plans[0];
    setDialogMode("create");
    setEditingScheduleId(null);
    setName("");
    setStartDate(getLocalReferenceDate());
    setTimezone(getLocalTimezone());
    setAvailableDaysOfWeek(DEFAULT_DAYS);
    setSlotsPerDay(1);
    setSlotWindows([
      {
        slotIndex: 0,
        startTime: "19:00",
        endTime: "20:30",
        crossesMidnight: false,
      },
    ]);
    setCalendarExceptions([]);
    setProjectionHorizonDays(28);
    setShowLowRiskPicker(false);
    setFormError(null);

    if (defaultPlan) {
      setPlanId(defaultPlan.id);
      const detail = await onEnsurePlanDetail(defaultPlan.id);
      // FR-008: Pre-select ONLY eligible PRINCIPAL topics by default
      const preselected = (detail?.principalTopics ?? [])
        .filter((t) => !t.archived && t.status !== "DOMINADO")
        .map((t) => t.id);
      setCycleTopicIds(preselected);
    } else {
      setPlanId("");
      setCycleTopicIds([]);
    }

    setDialogOpen(true);
  }

  async function openEditModal(detail: CyclicScheduleDetailResponse) {
    setDialogMode("edit");
    setEditingScheduleId(detail.id);
    setPlanId(detail.planId);
    setName(detail.name);
    setStartDate(detail.startDate);
    setTimezone(detail.timezone);
    setAvailableDaysOfWeek([...detail.availableDaysOfWeek]);
    setSlotsPerDay(detail.slotsPerDay);
    setSlotWindows(
      detail.slotWindows.map((w) => ({
        slotIndex: w.slotIndex,
        startTime: w.startTime,
        endTime: w.endTime,
        crossesMidnight: Boolean(w.crossesMidnight),
      }))
    );
    setCycleTopicIds(detail.cycleSlots.map((slot) => slot.topicId));
    setCalendarExceptions(
      detail.calendarExceptions.map((ex) => ({
        exceptionDate: ex.exceptionDate,
        exceptionType: ex.exceptionType,
        reason: ex.reason ?? "",
      }))
    );
    setProjectionHorizonDays(detail.projectionHorizonDays);
    setShowLowRiskPicker(
      detail.cycleSlots.some((slot) => slot.block === "BAIXO_RISCO")
    );
    setFormError(null);
    await onEnsurePlanDetail(detail.planId);
    setDialogOpen(true);
  }

  async function handlePlanChange(nextPlanId: string) {
    setPlanId(nextPlanId);
    const detail = await onEnsurePlanDetail(nextPlanId);
    const preselected = (detail?.principalTopics ?? [])
      .filter((t) => !t.archived && t.status !== "DOMINADO")
      .map((t) => t.id);
    setCycleTopicIds(preselected);
  }

  function toggleDay(day: DayOfWeekIso) {
    setAvailableDaysOfWeek((prev) =>
      prev.includes(day) ? prev.filter((d) => d !== day) : [...prev, day]
    );
  }

  function updateSlotWindow(idx: number, patch: Partial<SlotWindowDto>) {
    setSlotWindows((prev) =>
      prev.map((w, i) => (i === idx ? { ...w, ...patch, slotIndex: i } : w))
    );
  }

  function moveCycleSlot(index: number, delta: -1 | 1) {
    const target = index + delta;
    if (target < 0 || target >= cycleTopicIds.length) return;
    setCycleTopicIds((prev) => {
      const next = [...prev];
      const [item] = next.splice(index, 1);
      next.splice(target, 0, item);
      return next;
    });
  }

  function removeCycleSlot(index: number) {
    setCycleTopicIds((prev) => prev.filter((_, i) => i !== index));
  }

  function addTopicToCycle(topicId: string) {
    setCycleTopicIds((prev) => [...prev, topicId]);
  }

  function handleAddException() {
    if (!newExDate) return;
    if (calendarExceptions.some((ex) => ex.exceptionDate === newExDate)) {
      setFormError("Já existe uma exceção cadastrada para esta data.");
      return;
    }
    setFormError(null);
    setCalendarExceptions((prev) => [
      ...prev,
      {
        exceptionDate: newExDate,
        exceptionType: newExType,
        reason: newExReason.trim() || undefined,
      },
    ]);
    setNewExReason("");
  }

  function removeException(dateStr: string) {
    setCalendarExceptions((prev) =>
      prev.filter((ex) => ex.exceptionDate !== dateStr)
    );
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    const parsed = scheduleFormSchema.safeParse({
      planId,
      name,
      startDate,
      timezone,
      availableDaysOfWeek,
      slotsPerDay,
      slotWindows: slotWindows.map((w, i) => ({
        slotIndex: i,
        startTime: w.startTime,
        endTime: w.endTime,
        crossesMidnight: Boolean(w.crossesMidnight),
      })),
      cycleTopicIds,
      calendarExceptions: calendarExceptions.map((ex) => ({
        exceptionDate: ex.exceptionDate,
        exceptionType: ex.exceptionType,
        reason: ex.reason?.trim() || undefined,
      })),
      projectionHorizonDays,
    });

    if (!parsed.success) {
      setFormError(
        parsed.error.issues[0]?.message ||
          "Verifique os campos do cronograma antes de salvar."
      );
      return;
    }

    setFormError(null);
    setSubmitting(true);
    try {
      if (dialogMode === "create") {
        await onCreateSchedule(parsed.data);
      } else if (editingScheduleId) {
        const { planId: _ignoredPlanId, ...updatePayload } = parsed.data;
        void _ignoredPlanId;
        await onUpdateSchedule(editingScheduleId, {
          ...updatePayload,
          referenceDate: getLocalReferenceDate(),
        });
      }
      setDialogOpen(false);
    } catch (err) {
      setFormError(
        err instanceof Error
          ? err.message
          : "Não foi possível salvar o cronograma."
      );
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="flex flex-col gap-4">
      {/* Multi-Schedule Manager Card */}
      <section
        aria-labelledby="schedules-panel-title"
        className="rounded-2xl border border-outline bg-surface p-4"
      >
        <div className="flex items-center justify-between gap-2">
          <div>
            <h2
              id="schedules-panel-title"
              className="text-base font-semibold text-on-surface"
            >
              Cronogramas Cíclicos
            </h2>
            <p className="text-xs text-muted">
              Múltiplos turnos ou planos simultâneos
            </p>
          </div>
          <button
            type="button"
            onClick={() => void openCreateModal()}
            disabled={plans.length === 0}
            className="inline-flex items-center gap-1.5 rounded-lg bg-primary px-3 py-2 text-xs font-medium text-primary-foreground transition-opacity hover:opacity-90 disabled:opacity-50"
          >
            <Plus className="h-3.5 w-3.5" />
            <span>Novo</span>
          </button>
        </div>

        {plans.length === 0 ? (
          <p className="mt-3 rounded-xl border border-dashed border-outline p-3 text-xs text-muted">
            Cadastre primeiro um plano de estudos em{" "}
            <strong className="text-on-surface">Plano</strong> para criar um
            cronograma cíclico.
          </p>
        ) : schedules.length === 0 ? (
          <div className="mt-3 rounded-xl border border-dashed border-outline p-4 text-center">
            <p className="text-xs font-medium text-on-surface">
              Nenhum cronograma configurado ainda
            </p>
            <p className="mt-1 text-xs text-muted">
              Crie um cronograma para projetar seus tópicos 80/20 no calendário
              com horários definidos.
            </p>
          </div>
        ) : (
          <ul className="mt-3 flex flex-col gap-2">
            {schedules.map((sch) => {
              const isSelected = sch.id === selectedScheduleId;
              const isBusy = busyScheduleId === sch.id;
              return (
                <li
                  key={sch.id}
                  className={`rounded-xl border p-3 transition-colors ${
                    isSelected
                      ? "border-primary bg-primary-container/35"
                      : "border-outline bg-surface-muted/40 hover:bg-surface-subtle/40"
                  }`}
                >
                  <div className="flex items-start justify-between gap-2">
                    <button
                      type="button"
                      onClick={() => onSelectSchedule(sch.id)}
                      className="min-w-0 flex-1 text-left"
                    >
                      <div className="flex flex-wrap items-center gap-1.5">
                        <span className="truncate text-sm font-semibold text-on-surface">
                          {sch.name}
                        </span>
                        {statusBadge(sch.status)}
                      </div>
                      <p className="mt-0.5 truncate text-xs text-muted">
                        {sch.planTitle}
                      </p>
                      <div className="mt-1.5 flex flex-wrap items-center gap-2 font-mono text-[11px] text-on-surface-subtle tabular-nums">
                        <span>{sch.slotsPerDay} slot(s)/dia</span>
                        <span>·</span>
                        <span>{sch.activeSlotsCount} tópico(s) ativos</span>
                      </div>
                    </button>

                    <div className="flex shrink-0 items-center gap-1">
                      {isSelected && selectedScheduleDetail && (
                        <button
                          type="button"
                          onClick={() =>
                            void openEditModal(selectedScheduleDetail)
                          }
                          disabled={isBusy}
                          title="Editar cronograma"
                          aria-label={`Editar ${sch.name}`}
                          className="rounded-lg p-1.5 text-muted transition-colors hover:bg-surface hover:text-on-surface"
                        >
                          <Pencil className="h-3.5 w-3.5" />
                        </button>
                      )}
                      {sch.status === "ATIVO" ? (
                        <button
                          type="button"
                          onClick={() => void onChangeStatus(sch.id, "PAUSADO")}
                          disabled={isBusy}
                          title="Pausar cronograma"
                          aria-label={`Pausar ${sch.name}`}
                          className="rounded-lg p-1.5 text-muted transition-colors hover:bg-surface hover:text-warning"
                        >
                          <Pause className="h-3.5 w-3.5" />
                        </button>
                      ) : (
                        <button
                          type="button"
                          onClick={() => void onChangeStatus(sch.id, "ATIVO")}
                          disabled={isBusy}
                          title="Reativar cronograma"
                          aria-label={`Reativar ${sch.name}`}
                          className="rounded-lg p-1.5 text-muted transition-colors hover:bg-surface hover:text-success"
                        >
                          <Play className="h-3.5 w-3.5" />
                        </button>
                      )}
                      {sch.status !== "ARQUIVADO" && (
                        <button
                          type="button"
                          onClick={() =>
                            void onChangeStatus(sch.id, "ARQUIVADO")
                          }
                          disabled={isBusy}
                          title="Arquivar cronograma (preserva histórico)"
                          aria-label={`Arquivar ${sch.name}`}
                          className="rounded-lg p-1.5 text-muted transition-colors hover:bg-surface hover:text-on-surface"
                        >
                          <Archive className="h-3.5 w-3.5" />
                        </button>
                      )}
                      <button
                        type="button"
                        onClick={() => void onDeleteSchedule(sch)}
                        disabled={isBusy}
                        title="Excluir cronograma"
                        aria-label={`Excluir ${sch.name}`}
                        className="rounded-lg p-1.5 text-muted transition-colors hover:bg-error-container hover:text-error"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  </div>
                </li>
              );
            })}
          </ul>
        )}
      </section>

      {/* Fila Circular (80/20) Preview Card (mirrors Stitch design) */}
      {selectedScheduleDetail && (
        <section
          aria-labelledby="cycle-preview-title"
          className="rounded-2xl border border-outline bg-surface p-4"
        >
          <div className="flex items-center justify-between gap-2">
            <div>
              <h2
                id="cycle-preview-title"
                className="text-base font-semibold text-on-surface"
              >
                Fila Circular (80/20)
              </h2>
              <p className="text-xs text-muted">
                {selectedScheduleDetail.name} · Início{" "}
                {formatDatePtBr(selectedScheduleDetail.startDate)}
              </p>
            </div>
            <button
              type="button"
              onClick={() => void openEditModal(selectedScheduleDetail)}
              className="inline-flex items-center gap-1 rounded-full bg-primary-container px-2.5 py-1 text-xs font-medium text-primary-on-container transition-opacity hover:opacity-90"
            >
              <RefreshCw className="h-3 w-3" />
              <span>Editar ciclo</span>
            </button>
          </div>

          <div className="mt-3 flex flex-wrap gap-1">
            {DAYS_OF_WEEK.map((d) => {
              const active =
                selectedScheduleDetail.availableDaysOfWeek.includes(d.id);
              return (
                <span
                  key={d.id}
                  className={`rounded-md px-2 py-0.5 font-mono text-[10px] font-semibold ${
                    active
                      ? "bg-primary-container text-primary-on-container"
                      : "bg-surface-subtle text-muted opacity-50"
                  }`}
                >
                  {d.short}
                </span>
              );
            })}
          </div>

          <div className="mt-2.5 flex flex-wrap gap-1.5">
            {selectedScheduleDetail.slotWindows.map((w) => (
              <span
                key={w.slotIndex}
                className="rounded-md border border-outline bg-surface-muted px-2 py-0.5 font-mono text-[11px] text-on-surface-subtle tabular-nums"
              >
                Slot {w.slotIndex + 1}: {w.startTime}–{w.endTime}
                {w.crossesMidnight ? " (+1d)" : ""}
              </span>
            ))}
          </div>

          <ol className="mt-3 flex flex-col gap-1.5">
            {selectedScheduleDetail.cycleSlots.map((slot, idx) => (
              <li
                key={`${slot.slotOrder}-${slot.topicId}`}
                className={`flex items-center gap-2.5 rounded-lg border px-2.5 py-2 ${
                  !slot.eligibleForProjection
                    ? "border-outline bg-surface-subtle/60 opacity-60"
                    : slot.block === "PRINCIPAL"
                      ? "border-outline bg-surface"
                      : "border-outline bg-surface-muted"
                }`}
              >
                <span
                  className={`flex h-6 w-6 shrink-0 items-center justify-center rounded-full font-mono text-xs tabular-nums ${
                    slot.status === "DOMINADO"
                      ? "bg-success-container text-success-on-container"
                      : "bg-primary-container text-primary-on-container"
                  }`}
                >
                  {slot.status === "DOMINADO" ? (
                    <Check className="h-3.5 w-3.5" />
                  ) : (
                    idx + 1
                  )}
                </span>
                <div className="min-w-0 flex-1">
                  <p className="truncate text-xs font-medium text-on-surface">
                    {slot.title}
                  </p>
                  <p className="truncate text-[11px] text-muted">
                    {slot.subject}
                    {slot.block === "BAIXO_RISCO" ? " · Baixo Risco" : ""}
                    {!slot.eligibleForProjection
                      ? " · Fora da projeção (Dominado/Arquivado)"
                      : ""}
                  </p>
                </div>
              </li>
            ))}
          </ol>

          {selectedScheduleDetail.calendarExceptions.length > 0 && (
            <div className="mt-3 border-t border-outline pt-2.5">
              <p className="mb-1.5 flex items-center gap-1 text-[11px] font-semibold text-muted">
                <CalendarOff className="h-3.5 w-3.5" />
                Exceções de calendário (
                {selectedScheduleDetail.calendarExceptions.length})
              </p>
              <div className="flex flex-wrap gap-1.5">
                {selectedScheduleDetail.calendarExceptions.map((ex) => (
                  <span
                    key={ex.exceptionDate}
                    className={`rounded-full px-2 py-0.5 font-mono text-[11px] tabular-nums ${
                      ex.exceptionType === "BLOCKED"
                        ? "bg-warning-container text-warning-on-container"
                        : "bg-success-container text-success-on-container"
                    }`}
                  >
                    {formatDatePtBr(ex.exceptionDate)} ·{" "}
                    {ex.exceptionType === "BLOCKED" ? "Folga" : "Extra"}
                    {ex.reason ? ` (${ex.reason})` : ""}
                  </span>
                ))}
              </div>
            </div>
          )}

          {/* Status Legend */}
          <div className="mt-3 flex flex-wrap gap-3 border-t border-outline pt-2.5 text-[11px] text-muted">
            <span className="inline-flex items-center gap-1.5">
              <span className="h-2.5 w-2.5 rounded-full bg-success" />
              Concluído
            </span>
            <span className="inline-flex items-center gap-1.5">
              <span className="h-2.5 w-2.5 rounded-full bg-warning" />
              Não concluído
            </span>
            <span className="inline-flex items-center gap-1.5">
              <span className="h-2.5 w-2.5 rounded-full bg-primary" />
              Previsto
            </span>
            <span className="inline-flex items-center gap-1.5">
              <span className="h-2.5 w-2.5 rounded-full bg-error" />
              Conflito
            </span>
          </div>
        </section>
      )}

      {/* Create / Edit Schedule Modal */}
      {dialogOpen && (
        <div
          className="fixed inset-0 z-50 flex items-end justify-center bg-slate-950/55 p-0 sm:items-center sm:p-4"
          role="dialog"
          aria-modal="true"
          aria-labelledby="schedule-form-title"
        >
          <div className="flex max-h-[92vh] w-full max-w-2xl flex-col rounded-t-2xl border border-outline bg-surface shadow-elevated sm:rounded-2xl">
            <div className="flex items-center justify-between border-b border-outline px-5 py-4">
              <div>
                <h2
                  id="schedule-form-title"
                  className="text-lg font-semibold text-on-surface"
                >
                  {dialogMode === "create"
                    ? "Novo Cronograma Cíclico"
                    : "Editar Cronograma Cíclico"}
                </h2>
                <p className="text-xs text-muted">
                  Alterações reprojetam apenas sessões futuras pendentes deste
                  cronograma.
                </p>
              </div>
              <button
                type="button"
                onClick={() => setDialogOpen(false)}
                aria-label="Fechar formulário"
                className="rounded-full p-1.5 text-muted hover:bg-surface-subtle hover:text-on-surface"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            <form
              onSubmit={handleSubmit}
              className="flex flex-1 flex-col gap-5 overflow-y-auto px-5 py-4"
            >
              {/* Plan + Name */}
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <label className="flex flex-col gap-1 text-xs font-medium text-on-surface-subtle">
                  <span>Plano de Estudos</span>
                  <select
                    value={planId}
                    onChange={(e) => void handlePlanChange(e.target.value)}
                    disabled={dialogMode === "edit"}
                    required
                    className="rounded-lg border border-outline bg-surface px-3 py-2 text-sm text-on-surface focus:border-primary focus:outline-none disabled:opacity-60"
                  >
                    <option value="">Selecione um plano...</option>
                    {plans.map((p) => (
                      <option key={p.id} value={p.id}>
                        {p.title} ({p.targetExam})
                      </option>
                    ))}
                  </select>
                </label>

                <label className="flex flex-col gap-1 text-xs font-medium text-on-surface-subtle">
                  <span>Nome do cronograma</span>
                  <input
                    type="text"
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    placeholder="Ex.: Turno Manhã — Núcleo 80/20"
                    maxLength={120}
                    required
                    className="rounded-lg border border-outline bg-surface px-3 py-2 text-sm text-on-surface focus:border-primary focus:outline-none"
                  />
                </label>
              </div>

              {/* Start Date, Timezone, Horizon */}
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                <label className="flex flex-col gap-1 text-xs font-medium text-on-surface-subtle">
                  <span>Data de início</span>
                  <input
                    type="date"
                    value={startDate}
                    onChange={(e) => setStartDate(e.target.value)}
                    required
                    className="rounded-lg border border-outline bg-surface px-3 py-2 text-sm text-on-surface tabular-nums focus:border-primary focus:outline-none"
                  />
                </label>

                <label className="flex flex-col gap-1 text-xs font-medium text-on-surface-subtle">
                  <span>Fuso horário (IANA)</span>
                  <input
                    type="text"
                    value={timezone}
                    onChange={(e) => setTimezone(e.target.value)}
                    required
                    className="rounded-lg border border-outline bg-surface px-3 py-2 font-mono text-xs text-on-surface focus:border-primary focus:outline-none"
                  />
                </label>

                <label className="flex flex-col gap-1 text-xs font-medium text-on-surface-subtle">
                  <span>Horizonte (7–90 dias)</span>
                  <input
                    type="number"
                    min={7}
                    max={90}
                    value={projectionHorizonDays}
                    onChange={(e) =>
                      setProjectionHorizonDays(Number(e.target.value))
                    }
                    className="rounded-lg border border-outline bg-surface px-3 py-2 text-sm text-on-surface tabular-nums focus:border-primary focus:outline-none"
                  />
                </label>
              </div>

              {/* Days of Week */}
              <div className="flex flex-col gap-1.5">
                <span className="text-xs font-medium text-on-surface-subtle">
                  Dias disponíveis da semana
                </span>
                <div
                  role="group"
                  aria-label="Dias disponíveis da semana"
                  className="flex flex-wrap gap-1.5"
                >
                  {DAYS_OF_WEEK.map((d) => {
                    const checked = availableDaysOfWeek.includes(d.id);
                    return (
                      <button
                        key={d.id}
                        type="button"
                        aria-pressed={checked}
                        aria-label={d.label}
                        onClick={() => toggleDay(d.id)}
                        className={`rounded-full px-3 py-1.5 text-xs font-semibold transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary ${
                          checked
                            ? "bg-primary text-primary-foreground"
                            : "border border-outline bg-surface text-muted hover:bg-surface-subtle"
                        }`}
                      >
                        {d.short}
                      </button>
                    );
                  })}
                </div>
              </div>

              {/* Slots per Day & Slot Time Windows */}
              <div className="flex flex-col gap-2.5 rounded-xl border border-outline bg-surface-muted/50 p-3.5">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="text-xs font-semibold text-on-surface">
                    Janelas de horário por dia
                  </span>
                  <label className="inline-flex items-center gap-2 text-xs text-on-surface-subtle">
                    <span>Slots por dia:</span>
                    <input
                      type="number"
                      min={1}
                      max={12}
                      value={slotsPerDay}
                      onChange={(e) => {
                        const n = Math.max(
                          1,
                          Math.min(12, Number(e.target.value) || 1)
                        );
                        setSlotsPerDay(n);
                      }}
                      className="w-16 rounded-lg border border-outline bg-surface px-2 py-1 text-center text-sm text-on-surface tabular-nums"
                    />
                  </label>
                </div>

                <div className="flex flex-col gap-2">
                  {slotWindows.map((w, idx) => (
                    <div
                      key={idx}
                      className="flex flex-wrap items-center gap-2 rounded-lg border border-outline bg-surface p-2.5"
                    >
                      <span className="w-14 font-mono text-xs font-semibold text-primary tabular-nums">
                        Slot {idx + 1}
                      </span>
                      <input
                        type="time"
                        aria-label={`Hora de início do slot ${idx + 1}`}
                        value={w.startTime}
                        onChange={(e) =>
                          updateSlotWindow(idx, { startTime: e.target.value })
                        }
                        required
                        className="rounded-md border border-outline bg-surface px-2 py-1 text-xs text-on-surface tabular-nums"
                      />
                      <span className="text-xs text-muted">até</span>
                      <input
                        type="time"
                        aria-label={`Hora de fim do slot ${idx + 1}`}
                        value={w.endTime}
                        onChange={(e) =>
                          updateSlotWindow(idx, { endTime: e.target.value })
                        }
                        required
                        className="rounded-md border border-outline bg-surface px-2 py-1 text-xs text-on-surface tabular-nums"
                      />
                      <label className="ml-auto inline-flex cursor-pointer items-center gap-1.5 text-xs text-on-surface-subtle">
                        <input
                          type="checkbox"
                          checked={Boolean(w.crossesMidnight)}
                          onChange={(e) =>
                            updateSlotWindow(idx, {
                              crossesMidnight: e.target.checked,
                            })
                          }
                          className="h-3.5 w-3.5 rounded border-outline text-primary"
                        />
                        <span>Cruza meia-noite (+1d)</span>
                      </label>
                    </div>
                  ))}
                </div>
              </div>

              {/* Cycle Slots Builder (Pareto 80/20 pre-selection + optional Low-Risk) */}
              <div className="flex flex-col gap-2.5 rounded-xl border border-outline p-3.5">
                <div className="flex items-center justify-between">
                  <div>
                    <h3 className="text-xs font-semibold text-on-surface tabular-nums">
                      Ordem da Fila Circular ({cycleTopicIds.length} slot(s))
                    </h3>
                    <p className="text-[11px] text-muted">
                      Por padrão, apenas tópicos elegíveis do Bloco Principal
                      (80/20) são pré-selecionados. Você pode repetir tópicos
                      prioritários.
                    </p>
                  </div>
                </div>

                {cycleTopicIds.length === 0 ? (
                  <p className="rounded-lg border border-dashed border-outline p-3 text-center text-xs text-muted">
                    Adicione ao menos um tópico abaixo para montar o ciclo.
                  </p>
                ) : (
                  <ol className="flex flex-col gap-1.5">
                    {cycleTopicIds.map((tid, idx) => {
                      const topic = topicMap.get(tid);
                      return (
                        <li
                          key={`${idx}-${tid}`}
                          className="flex items-center gap-2 rounded-lg border border-outline bg-surface px-2.5 py-1.5"
                        >
                          <span className="flex h-5 w-5 shrink-0 items-center justify-center rounded-full bg-primary-container font-mono text-[11px] font-semibold text-primary-on-container tabular-nums">
                            {idx + 1}
                          </span>
                          <div className="min-w-0 flex-1">
                            <p className="truncate text-xs font-medium text-on-surface">
                              {topic ? topic.title : tid}
                            </p>
                            {topic && (
                              <p className="truncate text-[11px] text-muted">
                                {topic.subject} ·{" "}
                                {topic.block === "PRINCIPAL"
                                  ? "Principal 80/20"
                                  : "Baixo Risco"}
                              </p>
                            )}
                          </div>
                          <div className="flex items-center gap-0.5">
                            <button
                              type="button"
                              onClick={() => moveCycleSlot(idx, -1)}
                              disabled={idx === 0}
                              aria-label="Mover para cima"
                              className="rounded p-1 text-muted hover:bg-surface-subtle hover:text-on-surface disabled:opacity-30"
                            >
                              <ArrowUp className="h-3.5 w-3.5" />
                            </button>
                            <button
                              type="button"
                              onClick={() => moveCycleSlot(idx, 1)}
                              disabled={idx === cycleTopicIds.length - 1}
                              aria-label="Mover para baixo"
                              className="rounded p-1 text-muted hover:bg-surface-subtle hover:text-on-surface disabled:opacity-30"
                            >
                              <ArrowDown className="h-3.5 w-3.5" />
                            </button>
                            <button
                              type="button"
                              onClick={() => addTopicToCycle(tid)}
                              title="Repetir tópico no ciclo"
                              aria-label="Repetir tópico no ciclo"
                              className="rounded p-1 text-muted hover:bg-surface-subtle hover:text-primary"
                            >
                              <CopyPlus className="h-3.5 w-3.5" />
                            </button>
                            <button
                              type="button"
                              onClick={() => removeCycleSlot(idx)}
                              aria-label="Remover do ciclo"
                              className="rounded p-1 text-muted hover:bg-error-container hover:text-error"
                            >
                              <X className="h-3.5 w-3.5" />
                            </button>
                          </div>
                        </li>
                      );
                    })}
                  </ol>
                )}

                {/* Add Principal Topics */}
                <div className="mt-1">
                  <p className="mb-1.5 text-[11px] font-semibold text-primary">
                    Adicionar do Bloco Principal (80/20)
                  </p>
                  {eligiblePrincipalTopics.length === 0 ? (
                    <p className="text-[11px] text-muted">
                      Nenhum tópico elegível no Bloco Principal deste plano.
                    </p>
                  ) : (
                    <div className="flex flex-wrap gap-1.5">
                      {eligiblePrincipalTopics.map((t) => (
                        <button
                          key={t.id}
                          type="button"
                          onClick={() => addTopicToCycle(t.id)}
                          className="inline-flex items-center gap-1 rounded-full border border-primary/30 bg-primary-container/50 px-2.5 py-1 text-[11px] font-medium text-primary-on-container hover:bg-primary-container"
                        >
                          <Plus className="h-3 w-3" />
                          <span>
                            {t.subject}: {t.title}
                          </span>
                        </button>
                      ))}
                    </div>
                  )}
                </div>

                {/* Explicit Optional Low-Risk Section */}
                {eligibleLowRiskTopics.length > 0 && (
                  <div className="mt-1 border-t border-outline pt-2">
                    <button
                      type="button"
                      onClick={() => setShowLowRiskPicker((v) => !v)}
                      className="text-[11px] font-medium text-muted underline-offset-2 hover:text-on-surface hover:underline"
                    >
                      {showLowRiskPicker
                        ? "Ocultar tópicos de Baixo Risco"
                        : `Incluir opcionalmente tópicos de Baixo Risco (${eligibleLowRiskTopics.length})`}
                    </button>
                    {showLowRiskPicker && (
                      <div className="mt-2 flex flex-wrap gap-1.5 rounded-lg bg-surface-muted p-2">
                        {eligibleLowRiskTopics.map((t) => (
                          <button
                            key={t.id}
                            type="button"
                            onClick={() => addTopicToCycle(t.id)}
                            className="inline-flex items-center gap-1 rounded-full border border-outline bg-surface px-2.5 py-1 text-[11px] text-on-surface-muted hover:text-on-surface"
                          >
                            <Plus className="h-3 w-3" />
                            <span>
                              {t.subject}: {t.title}
                            </span>
                          </button>
                        ))}
                      </div>
                    )}
                  </div>
                )}
              </div>

              {/* Calendar Exceptions */}
              <div className="flex flex-col gap-2 rounded-xl border border-outline bg-surface-muted/40 p-3.5">
                <span className="text-xs font-semibold text-on-surface">
                  Exceções de calendário (folgas ou dias extras)
                </span>
                <div className="grid grid-cols-1 gap-2 sm:grid-cols-12">
                  <input
                    type="date"
                    aria-label="Data da exceção de calendário"
                    value={newExDate}
                    onChange={(e) => setNewExDate(e.target.value)}
                    className="rounded-lg border border-outline bg-surface px-2.5 py-1.5 text-xs text-on-surface tabular-nums sm:col-span-3"
                  />
                  <select
                    aria-label="Tipo de exceção de calendário"
                    value={newExType}
                    onChange={(e) =>
                      setNewExType(e.target.value as CalendarExceptionType)
                    }
                    className="rounded-lg border border-outline bg-surface px-2.5 py-1.5 text-xs text-on-surface sm:col-span-3"
                  >
                    <option value="BLOCKED">Folga (Bloqueado)</option>
                    <option value="AVAILABLE">Dia extra (Liberado)</option>
                  </select>
                  <input
                    type="text"
                    aria-label="Motivo da exceção de calendário"
                    value={newExReason}
                    onChange={(e) => setNewExReason(e.target.value)}
                    placeholder="Motivo opcional (ex.: Feriado)"
                    maxLength={160}
                    className="rounded-lg border border-outline bg-surface px-2.5 py-1.5 text-xs text-on-surface sm:col-span-4"
                  />
                  <button
                    type="button"
                    onClick={handleAddException}
                    className="rounded-lg border border-outline bg-surface px-3 py-1.5 text-xs font-medium text-on-surface hover:bg-surface-subtle sm:col-span-2"
                  >
                    Adicionar
                  </button>
                </div>

                {calendarExceptions.length > 0 && (
                  <div className="flex flex-wrap gap-1.5 pt-1">
                    {calendarExceptions.map((ex) => (
                      <span
                        key={ex.exceptionDate}
                        className="inline-flex items-center gap-1.5 rounded-full border border-outline bg-surface px-2.5 py-1 text-[11px] text-on-surface"
                      >
                        <span className="font-mono tabular-nums">
                          {formatDatePtBr(ex.exceptionDate)}
                        </span>
                        <span>·</span>
                        <span>
                          {ex.exceptionType === "BLOCKED" ? "Folga" : "Extra"}
                        </span>
                        {ex.reason && (
                          <span className="text-muted">({ex.reason})</span>
                        )}
                        <button
                          type="button"
                          onClick={() => removeException(ex.exceptionDate)}
                          aria-label={`Remover exceção ${ex.exceptionDate}`}
                          className="text-muted hover:text-error"
                        >
                          <X className="h-3 w-3" />
                        </button>
                      </span>
                    ))}
                  </div>
                )}
              </div>

              {formError && (
                <div
                  role="alert"
                  className="flex items-start gap-2 rounded-lg border border-error/40 bg-error-container px-3 py-2 text-xs text-error-on-container"
                >
                  <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>{formError}</span>
                </div>
              )}

              <div className="flex items-center justify-end gap-2 border-t border-outline pt-3">
                <button
                  type="button"
                  onClick={() => setDialogOpen(false)}
                  disabled={submitting}
                  className="rounded-lg border border-outline bg-surface px-4 py-2 text-sm font-medium text-on-surface hover:bg-surface-subtle"
                >
                  Cancelar
                </button>
                <button
                  type="submit"
                  disabled={submitting}
                  className="rounded-lg bg-primary px-4 py-2 text-sm font-medium text-primary-foreground hover:opacity-90 disabled:opacity-50"
                >
                  {submitting
                    ? "Salvando..."
                    : dialogMode === "create"
                      ? "Criar e projetar ciclo"
                      : "Salvar alterações"}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
