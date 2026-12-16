"use client";

import { useEffect, useMemo, useState } from "react";
import {
  AlertTriangle,
  Archive,
  ArrowDown,
  ArrowUp,
  CalendarOff,
  Check,
  Copy,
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
  DaySlotDto,
  DaySlotTopicResponse,
  ParetoBlock,
  StudyPlanDetailResponse,
  StudyPlanSummaryResponse,
  TopicPriority,
  TopicStatus,
  UpdateScheduleRequest,
  WeekDaySlotsDto,
  WeekDaySlotsResponse,
} from "@/lib/api/types";
import {
  formatDatePtBr,
  getLocalReferenceDate,
  getLocalTimezone,
} from "@/lib/date/formatters";
import {
  addDaysIso,
  ALL_DAYS_OF_WEEK_ISO,
  isoDateToDayOfWeekIso,
  MAX_SLOTS_PER_DAY,
  scheduleFormSchema,
} from "@/lib/validation/scheduleSchemas";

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
  externalCreateRequest?: { date: string; nonce: number } | null;
}

interface SelectableTopicOption {
  id: string;
  subject: string;
  title: string;
  block: ParetoBlock;
  priority: TopicPriority;
  status: TopicStatus;
  archived: boolean;
  eligibleForProjection: boolean;
}

export const DAYS_OF_WEEK: {
  id: DayOfWeekIso;
  short: string;
  chipLabel: string;
  label: string;
}[] = [
  { id: "MONDAY", short: "SEG", chipLabel: "Seg", label: "Segunda-feira" },
  { id: "TUESDAY", short: "TER", chipLabel: "Ter", label: "Terça-feira" },
  { id: "WEDNESDAY", short: "QUA", chipLabel: "Qua", label: "Quarta-feira" },
  { id: "THURSDAY", short: "QUI", chipLabel: "Qui", label: "Quinta-feira" },
  { id: "FRIDAY", short: "SEX", chipLabel: "Sex", label: "Sexta-feira" },
  { id: "SATURDAY", short: "SÁB", chipLabel: "Sáb", label: "Sábado" },
  { id: "SUNDAY", short: "DOM", chipLabel: "Dom", label: "Domingo" },
];

const DAY_META_BY_ID: Record<DayOfWeekIso, (typeof DAYS_OF_WEEK)[number]> =
  Object.fromEntries(DAYS_OF_WEEK.map((d) => [d.id, d])) as Record<
    DayOfWeekIso,
    (typeof DAYS_OF_WEEK)[number]
  >;

export function createEmptyWeekDays(): WeekDaySlotsDto[] {
  return ALL_DAYS_OF_WEEK_ISO.map((dayOfWeek) => ({
    dayOfWeek,
    slots: [],
  }));
}

export function normalizeWeekDaysForForm(
  sparseWeekDays?: WeekDaySlotsResponse[] | null
): WeekDaySlotsDto[] {
  const byDay = new Map<DayOfWeekIso, DaySlotDto[]>();
  for (const item of sparseWeekDays ?? []) {
    const ordered = [...(item.slots ?? [])]
      .sort((a, b) => a.position - b.position)
      .map((slot) => ({
        startTime: slot.startTime,
        endTime: slot.endTime,
        crossesMidnight: Boolean(slot.crossesMidnight),
        topicId: slot.topic.id,
      }));
    byDay.set(item.dayOfWeek, ordered);
  }

  return ALL_DAYS_OF_WEEK_ISO.map((dayOfWeek) => ({
    dayOfWeek,
    slots: byDay.get(dayOfWeek) ?? [],
  }));
}

function suggestNextSlotWindow(existingSlots: DaySlotDto[]): {
  startTime: string;
  endTime: string;
  crossesMidnight: boolean;
} {
  if (existingSlots.length === 0) {
    return { startTime: "19:00", endTime: "20:30", crossesMidnight: false };
  }
  const last = existingSlots[existingSlots.length - 1];
  const [eh, em] = last.endTime.split(":").map(Number);
  if (
    last.crossesMidnight ||
    Number.isNaN(eh) ||
    Number.isNaN(em) ||
    eh * 60 + em + 75 >= 24 * 60
  ) {
    return { startTime: "22:00", endTime: "23:00", crossesMidnight: false };
  }
  const nextStartMinutes = eh * 60 + em + 15;
  const nextEndMinutes = Math.min(nextStartMinutes + 60, 23 * 60 + 59);
  const fmt = (mins: number) =>
    `${String(Math.floor(mins / 60)).padStart(2, "0")}:${String(mins % 60).padStart(2, "0")}`;
  return {
    startTime: fmt(nextStartMinutes),
    endTime: fmt(nextEndMinutes),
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
  externalCreateRequest,
}: ScheduleManagerPanelProps) {
  const [dialogOpen, setDialogOpen] = useState(false);
  const [dialogMode, setDialogMode] = useState<"create" | "edit">("create");
  const [editingScheduleId, setEditingScheduleId] = useState<string | null>(
    null
  );

  // Core schedule fields
  const [planId, setPlanId] = useState("");
  const [name, setName] = useState("");
  const [startDate, setStartDate] = useState(() => getLocalReferenceDate());
  const [endDate, setEndDate] = useState(() =>
    addDaysIso(getLocalReferenceDate(), 28)
  );
  const [endDateTouched, setEndDateTouched] = useState(false);
  const [timezone, setTimezone] = useState(() => getLocalTimezone());

  // 7-day per-weekday queues
  const [weekDays, setWeekDays] = useState<WeekDaySlotsDto[]>(() =>
    createEmptyWeekDays()
  );
  const [activeDayOfWeek, setActiveDayOfWeek] =
    useState<DayOfWeekIso>("MONDAY");

  // Hydrated slot topics from edit payload (preserves DOMINADO / archived topic labels per US4)
  const [hydratedSlotTopics, setHydratedSlotTopics] = useState<
    Record<string, DaySlotTopicResponse>
  >({});

  // Copy queue to other weekdays state
  const [copyMenuOpen, setCopyMenuOpen] = useState(false);
  const [copyTargetDays, setCopyTargetDays] = useState<DayOfWeekIso[]>([]);

  // Calendar exceptions
  const [calendarExceptions, setCalendarExceptions] = useState<
    CalendarExceptionDto[]
  >([]);
  const [newExDate, setNewExDate] = useState(() => getLocalReferenceDate());
  const [newExType, setNewExType] = useState<CalendarExceptionType>("BLOCKED");
  const [newExReason, setNewExReason] = useState("");
  const [newExSourceDay, setNewExSourceDay] = useState<DayOfWeekIso | "">("");

  // Pareto 80/20 Low-Risk optional toggle
  const [showLowRiskPicker, setShowLowRiskPicker] = useState(false);

  // Validation & submission state
  const [submitting, setSubmitting] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [slotErrorsByKey, setSlotErrorsByKey] = useState<
    Record<string, string>
  >({});

  const todayIso = getLocalReferenceDate();

  const activePlans = useMemo(
    () => plans.filter((p) => p.status === "ATIVO"),
    [plans]
  );

  const currentPlanDetail = planId ? (planDetailsById[planId] ?? null) : null;

  const topicMap = useMemo(() => {
    const map = new Map<string, SelectableTopicOption>();
    if (currentPlanDetail) {
      for (const t of currentPlanDetail.principalTopics) {
        map.set(t.id, {
          id: t.id,
          subject: t.subject,
          title: t.title,
          block: t.block,
          priority: t.priority,
          status: t.status,
          archived: t.archived,
          eligibleForProjection: !t.archived && t.status !== "DOMINADO",
        });
      }
      for (const t of currentPlanDetail.lowRiskTopics) {
        map.set(t.id, {
          id: t.id,
          subject: t.subject,
          title: t.title,
          block: t.block,
          priority: t.priority,
          status: t.status,
          archived: t.archived,
          eligibleForProjection: !t.archived && t.status !== "DOMINADO",
        });
      }
    }
    for (const hydrated of Object.values(hydratedSlotTopics)) {
      if (!map.has(hydrated.id)) {
        map.set(hydrated.id, {
          id: hydrated.id,
          subject: hydrated.subject,
          title: hydrated.title,
          block: hydrated.block,
          priority: hydrated.priority,
          status: hydrated.status,
          archived:
            !hydrated.eligibleForProjection && hydrated.status !== "DOMINADO",
          eligibleForProjection: hydrated.eligibleForProjection,
        });
      }
    }
    return map;
  }, [currentPlanDetail, hydratedSlotTopics]);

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

  const populatedDays = useMemo(
    () =>
      weekDays.filter((wd) => wd.slots.length > 0).map((wd) => wd.dayOfWeek),
    [weekDays]
  );

  const totalWeeklySlots = useMemo(
    () => weekDays.reduce((acc, wd) => acc + wd.slots.length, 0),
    [weekDays]
  );

  const activeDayIndex = useMemo(
    () =>
      Math.max(
        0,
        weekDays.findIndex((wd) => wd.dayOfWeek === activeDayOfWeek)
      ),
    [weekDays, activeDayOfWeek]
  );

  const activeDayQueue = weekDays[activeDayIndex] ?? {
    dayOfWeek: activeDayOfWeek,
    slots: [],
  };

  const newExWeekday = useMemo(
    () => isoDateToDayOfWeekIso(newExDate),
    [newExDate]
  );

  const newExNeedsSourceDay = useMemo(() => {
    if (newExType !== "AVAILABLE" || !newExWeekday) return false;
    return !populatedDays.includes(newExWeekday);
  }, [newExType, newExWeekday, populatedDays]);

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

  useEffect(() => {
    if (externalCreateRequest) {
      void openCreateModal(externalCreateRequest.date);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [externalCreateRequest]);

  async function openCreateModal(initialStartDate?: string) {
    const defaultPlan = activePlans[0] ?? plans[0];
    const initialStart = initialStartDate || getLocalReferenceDate();
    setDialogMode("create");
    setEditingScheduleId(null);
    setName("");
    setStartDate(initialStart);
    setEndDate(addDaysIso(initialStart, 28));
    setEndDateTouched(false);
    setTimezone(getLocalTimezone());
    setWeekDays(createEmptyWeekDays());
    setActiveDayOfWeek("MONDAY");
    setHydratedSlotTopics({});
    setCopyMenuOpen(false);
    setCopyTargetDays([]);
    setCalendarExceptions([]);
    setNewExDate(initialStart);
    setNewExType("BLOCKED");
    setNewExReason("");
    setNewExSourceDay("");
    setShowLowRiskPicker(false);
    setFormError(null);
    setSlotErrorsByKey({});

    if (defaultPlan) {
      setPlanId(defaultPlan.id);
      await onEnsurePlanDetail(defaultPlan.id);
    } else {
      setPlanId("");
    }

    setDialogOpen(true);
  }

  async function openEditModal(detail: CyclicScheduleDetailResponse) {
    const normalized = normalizeWeekDaysForForm(detail.weekDays);
    const hydratedMap: Record<string, DaySlotTopicResponse> = {};
    let hasLowRisk = false;

    for (const wd of detail.weekDays ?? []) {
      for (const slot of wd.slots ?? []) {
        hydratedMap[slot.topic.id] = slot.topic;
        if (slot.topic.block === "BAIXO_RISCO") {
          hasLowRisk = true;
        }
      }
    }

    const firstPopulatedDay =
      normalized.find((wd) => wd.slots.length > 0)?.dayOfWeek ?? "MONDAY";

    setDialogMode("edit");
    setEditingScheduleId(detail.id);
    setPlanId(detail.planId);
    setName(detail.name);
    setStartDate(detail.startDate);
    setEndDate(detail.endDate);
    setEndDateTouched(true);
    setTimezone(detail.timezone);
    setWeekDays(normalized);
    setActiveDayOfWeek(firstPopulatedDay);
    setHydratedSlotTopics(hydratedMap);
    setCopyMenuOpen(false);
    setCopyTargetDays([]);
    setCalendarExceptions(
      (detail.calendarExceptions ?? []).map((ex) => ({
        exceptionDate: ex.exceptionDate,
        exceptionType: ex.exceptionType,
        reason: ex.reason ?? "",
        sourceDayOfWeek: ex.sourceDayOfWeek ?? null,
      }))
    );
    setNewExDate(detail.startDate);
    setNewExType("BLOCKED");
    setNewExReason("");
    setNewExSourceDay("");
    setShowLowRiskPicker(hasLowRisk);
    setFormError(null);
    setSlotErrorsByKey({});

    await onEnsurePlanDetail(detail.planId);
    setDialogOpen(true);
  }

  async function handlePlanChange(nextPlanId: string) {
    setPlanId(nextPlanId);
    setSlotErrorsByKey({});
    setFormError(null);
    const detail = nextPlanId ? await onEnsurePlanDetail(nextPlanId) : null;
    const defaultTopicId =
      (detail?.principalTopics ?? []).find(
        (t) => !t.archived && t.status !== "DOMINADO"
      )?.id ?? "";
    setWeekDays((prev) =>
      prev.map((wd) => ({
        ...wd,
        slots: wd.slots.map((s) => ({ ...s, topicId: defaultTopicId })),
      }))
    );
  }

  function handleStartDateChange(nextStartDate: string) {
    setStartDate(nextStartDate);
    const year = Number(nextStartDate.slice(0, 4));
    if (
      dialogMode === "create" &&
      !endDateTouched &&
      /^\d{4}-\d{2}-\d{2}$/.test(nextStartDate) &&
      year >= 1900 &&
      year <= 2100
    ) {
      setEndDate(addDaysIso(nextStartDate, 28));
    }
  }

  function updateDaySlots(
    day: DayOfWeekIso,
    updater: (prev: DaySlotDto[]) => DaySlotDto[]
  ) {
    setSlotErrorsByKey({});
    setFormError(null);
    setWeekDays((prev) =>
      prev.map((wd) =>
        wd.dayOfWeek === day ? { ...wd, slots: updater(wd.slots) } : wd
      )
    );
  }

  function handleAddSlotToActiveDay() {
    if (activeDayQueue.slots.length >= MAX_SLOTS_PER_DAY) return;
    const windowSuggestion = suggestNextSlotWindow(activeDayQueue.slots);
    const defaultTopicId =
      eligiblePrincipalTopics[0]?.id ??
      (showLowRiskPicker ? eligibleLowRiskTopics[0]?.id : undefined) ??
      "";
    updateDaySlots(activeDayOfWeek, (prev) => [
      ...prev,
      {
        ...windowSuggestion,
        topicId: defaultTopicId,
      },
    ]);
  }

  function handlePatchSlot(slotIdx: number, patch: Partial<DaySlotDto>) {
    updateDaySlots(activeDayOfWeek, (prev) =>
      prev.map((slot, idx) => (idx === slotIdx ? { ...slot, ...patch } : slot))
    );
  }

  function handleMoveSlot(slotIdx: number, delta: -1 | 1) {
    const targetIdx = slotIdx + delta;
    if (targetIdx < 0 || targetIdx >= activeDayQueue.slots.length) return;
    updateDaySlots(activeDayOfWeek, (prev) => {
      const next = [...prev];
      const [moved] = next.splice(slotIdx, 1);
      next.splice(targetIdx, 0, moved);
      return next;
    });
  }

  function handleDuplicateSlot(slotIdx: number) {
    if (activeDayQueue.slots.length >= MAX_SLOTS_PER_DAY) return;
    updateDaySlots(activeDayOfWeek, (prev) => {
      const source = prev[slotIdx];
      if (!source) return prev;
      const suggestedWindow = suggestNextSlotWindow(prev);
      const copy: DaySlotDto = {
        startTime: suggestedWindow.startTime,
        endTime: suggestedWindow.endTime,
        crossesMidnight: suggestedWindow.crossesMidnight,
        topicId: source.topicId,
      };
      const next = [...prev];
      next.splice(slotIdx + 1, 0, copy);
      return next;
    });
  }

  function handleRemoveSlot(slotIdx: number) {
    updateDaySlots(activeDayOfWeek, (prev) =>
      prev.filter((_, idx) => idx !== slotIdx)
    );
  }

  function toggleCopyTargetDay(day: DayOfWeekIso) {
    setCopyTargetDays((prev) =>
      prev.includes(day) ? prev.filter((d) => d !== day) : [...prev, day]
    );
  }

  function handleApplyCopyToDays() {
    if (copyTargetDays.length === 0) return;
    const clonedSlots = activeDayQueue.slots.map((s) => ({ ...s }));
    const targetSet = new Set(copyTargetDays);
    setSlotErrorsByKey({});
    setFormError(null);
    setWeekDays((prev) =>
      prev.map((wd) =>
        targetSet.has(wd.dayOfWeek)
          ? { ...wd, slots: clonedSlots.map((s) => ({ ...s })) }
          : wd
      )
    );
    setCopyMenuOpen(false);
    setCopyTargetDays([]);
  }

  function handleAddException() {
    if (!newExDate) return;
    if (calendarExceptions.some((ex) => ex.exceptionDate === newExDate)) {
      setFormError("Já existe uma exceção cadastrada para esta data.");
      return;
    }
    if (newExType === "AVAILABLE" && newExNeedsSourceDay && !newExSourceDay) {
      setFormError(
        "Selecione de qual dia da semana copiar os slots para este dia extra."
      );
      return;
    }
    setFormError(null);
    setCalendarExceptions((prev) => [
      ...prev,
      {
        exceptionDate: newExDate,
        exceptionType: newExType,
        reason: newExReason.trim() || undefined,
        sourceDayOfWeek:
          newExType === "AVAILABLE" && newExSourceDay
            ? newExSourceDay
            : undefined,
      },
    ]);
    setNewExReason("");
    setNewExSourceDay("");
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
      endDate,
      timezone,
      weekDays: weekDays.map((wd) => ({
        dayOfWeek: wd.dayOfWeek,
        slots: wd.slots.map((slot) => ({
          startTime: slot.startTime,
          endTime: slot.endTime,
          crossesMidnight: Boolean(slot.crossesMidnight),
          topicId: slot.topicId,
        })),
      })),
      calendarExceptions: calendarExceptions.map((ex) => ({
        exceptionDate: ex.exceptionDate,
        exceptionType: ex.exceptionType,
        reason: ex.reason?.trim() || undefined,
        sourceDayOfWeek:
          ex.exceptionType === "AVAILABLE"
            ? (ex.sourceDayOfWeek ?? undefined)
            : undefined,
      })),
    });

    if (!parsed.success) {
      const nextSlotErrors: Record<string, string> = {};
      let firstErrorDay: DayOfWeekIso | null = null;

      for (const issue of parsed.error.issues) {
        if (
          issue.path[0] === "weekDays" &&
          typeof issue.path[1] === "number" &&
          issue.path[2] === "slots" &&
          typeof issue.path[3] === "number"
        ) {
          const dayIdx = issue.path[1];
          const slotIdx = issue.path[3];
          const dayId = weekDays[dayIdx]?.dayOfWeek;
          if (dayId) {
            if (!firstErrorDay) firstErrorDay = dayId;
            const key = `${dayId}:${slotIdx}`;
            if (!nextSlotErrors[key]) {
              nextSlotErrors[key] = issue.message;
            }
          }
        }
      }

      setSlotErrorsByKey(nextSlotErrors);
      if (firstErrorDay && firstErrorDay !== activeDayOfWeek) {
        setActiveDayOfWeek(firstErrorDay);
      }

      setFormError(
        parsed.error.issues[0]?.message ||
          "Verifique os campos do cronograma antes de salvar."
      );
      return;
    }

    setSlotErrorsByKey({});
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

  const isEndDateInPastInForm = Boolean(endDate && endDate < todayIso);

  return (
    <div className="flex min-w-0 flex-col gap-4">
      {/* Multi-Schedule Manager Card */}
      <section
        aria-labelledby="schedules-panel-title"
        className="rounded-2xl border border-outline bg-surface p-4"
      >
        <div className="flex items-center justify-between gap-2">
          <div className="min-w-0">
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
            className="inline-flex shrink-0 items-center gap-1.5 rounded-lg bg-primary px-3 py-2 text-xs font-medium text-primary-foreground transition-opacity hover:opacity-90 disabled:opacity-50"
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
              Crie um cronograma com data fim e slots por dia da semana para
              projetar seus tópicos 80/20 no calendário.
            </p>
          </div>
        ) : (
          <ul className="mt-3 flex flex-col gap-2">
            {schedules.map((sch) => {
              const isSelected = sch.id === selectedScheduleId;
              const isBusy = busyScheduleId === sch.id;
              const hasPastEndWarning =
                sch.warnings?.includes("END_DATE_IN_PAST") ||
                sch.endDate < todayIso;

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
                      <div className="mt-1.5 flex flex-wrap items-center gap-x-2 gap-y-1 font-mono text-[11px] text-on-surface-subtle tabular-nums">
                        <span>
                          {formatDatePtBr(sch.startDate)} –{" "}
                          {formatDatePtBr(sch.endDate)}
                        </span>
                        <span>·</span>
                        <span>{sch.weeklySlotsCount} slot(s)/semana</span>
                      </div>
                      {hasPastEndWarning && (
                        <p className="mt-1 inline-flex items-center gap-1 rounded-md bg-warning-container px-2 py-0.5 text-[11px] font-medium text-warning-on-container">
                          <AlertTriangle className="h-3 w-3 shrink-0" />
                          <span>
                            Período encerrado — estenda a data fim para novas
                            sessões
                          </span>
                        </p>
                      )}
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

      {/* Weekly Schedule Preview Card */}
      {selectedScheduleDetail && (
        <section
          aria-labelledby="cycle-preview-title"
          className="rounded-2xl border border-outline bg-surface p-4"
        >
          <div className="flex flex-wrap items-start justify-between gap-2">
            <div className="min-w-0">
              <h2
                id="cycle-preview-title"
                className="text-base font-semibold text-on-surface"
              >
                Modelo Semanal (80/20)
              </h2>
              <p className="text-xs text-muted tabular-nums">
                {selectedScheduleDetail.name} ·{" "}
                {formatDatePtBr(selectedScheduleDetail.startDate)} –{" "}
                {formatDatePtBr(selectedScheduleDetail.endDate)}
              </p>
            </div>
            <button
              type="button"
              onClick={() => void openEditModal(selectedScheduleDetail)}
              className="inline-flex shrink-0 items-center gap-1 rounded-full bg-primary-container px-2.5 py-1 text-xs font-medium text-primary-on-container transition-opacity hover:opacity-90"
            >
              <RefreshCw className="h-3 w-3" />
              <span>Editar ciclo</span>
            </button>
          </div>

          {(selectedScheduleDetail.warnings?.includes("END_DATE_IN_PAST") ||
            selectedScheduleDetail.endDate < todayIso) && (
            <div
              role="status"
              className="mt-3 flex items-start gap-2 rounded-lg border border-warning/40 bg-warning-container px-3 py-2 text-xs text-warning-on-container"
            >
              <AlertTriangle className="mt-0.5 h-3.5 w-3.5 shrink-0" />
              <span>
                A data fim deste cronograma já passou. O histórico está
                preservado; edite a data fim caso queira projetar novas sessões.
              </span>
            </div>
          )}

          <div className="mt-3 flex flex-wrap gap-1">
            {DAYS_OF_WEEK.map((d) => {
              const count =
                selectedScheduleDetail.weekDays.find(
                  (wd) => wd.dayOfWeek === d.id
                )?.slots.length ?? 0;
              const active = count > 0;
              return (
                <span
                  key={d.id}
                  className={`rounded-md px-2 py-0.5 font-mono text-[10px] font-semibold tabular-nums ${
                    active
                      ? "bg-primary-container text-primary-on-container"
                      : "bg-surface-subtle text-muted opacity-55"
                  }`}
                >
                  {d.short} ({count})
                </span>
              );
            })}
          </div>

          <div className="mt-3 flex flex-col gap-2.5">
            {selectedScheduleDetail.weekDays.map((wd) => {
              const dayMeta = DAY_META_BY_ID[wd.dayOfWeek];
              return (
                <div
                  key={wd.dayOfWeek}
                  className="rounded-xl border border-outline bg-surface-muted/35 p-2.5"
                >
                  <p className="mb-1.5 text-xs font-semibold text-on-surface">
                    {dayMeta?.label ?? wd.dayOfWeek}
                  </p>
                  <ol className="flex flex-col gap-1.5">
                    {wd.slots.map((slot) => (
                      <li
                        key={`${wd.dayOfWeek}-${slot.position}`}
                        className={`flex items-center gap-2 rounded-lg border px-2.5 py-1.5 ${
                          !slot.topic.eligibleForProjection
                            ? "border-outline bg-surface-subtle/60 opacity-70"
                            : slot.topic.block === "PRINCIPAL"
                              ? "border-outline bg-surface"
                              : "border-outline bg-surface-muted"
                        }`}
                      >
                        <span
                          className={`flex h-5 w-5 shrink-0 items-center justify-center rounded-full font-mono text-[11px] tabular-nums ${
                            slot.topic.status === "DOMINADO"
                              ? "bg-success-container text-success-on-container"
                              : "bg-primary-container text-primary-on-container"
                          }`}
                        >
                          {slot.topic.status === "DOMINADO" ? (
                            <Check className="h-3 w-3" />
                          ) : (
                            slot.position + 1
                          )}
                        </span>
                        <div className="min-w-0 flex-1">
                          <div className="flex flex-wrap items-center gap-1.5">
                            <span className="font-mono text-[11px] font-semibold text-primary tabular-nums">
                              {slot.startTime}–{slot.endTime}
                              {slot.crossesMidnight ? " (+1d)" : ""}
                            </span>
                            <span className="truncate text-xs font-medium text-on-surface">
                              {slot.topic.title}
                            </span>
                          </div>
                          <p className="truncate text-[11px] text-muted">
                            {slot.topic.subject}
                            {slot.topic.block === "BAIXO_RISCO"
                              ? " · Baixo Risco"
                              : ""}
                            {!slot.topic.eligibleForProjection
                              ? " · Fora da projeção (Dominado/Arquivado)"
                              : ""}
                          </p>
                        </div>
                      </li>
                    ))}
                  </ol>
                </div>
              );
            })}
          </div>

          {selectedScheduleDetail.calendarExceptions.length > 0 && (
            <div className="mt-3 border-t border-outline pt-2.5">
              <p className="mb-1.5 flex items-center gap-1 text-[11px] font-semibold text-muted">
                <CalendarOff className="h-3.5 w-3.5" />
                Exceções de calendário (
                {selectedScheduleDetail.calendarExceptions.length})
              </p>
              <div className="flex flex-wrap gap-1.5">
                {selectedScheduleDetail.calendarExceptions.map((ex) => {
                  const outOfRange =
                    ex.exceptionDate < selectedScheduleDetail.startDate ||
                    ex.exceptionDate > selectedScheduleDetail.endDate;
                  return (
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
                      {ex.sourceDayOfWeek
                        ? ` (fila ${DAY_META_BY_ID[ex.sourceDayOfWeek]?.short ?? ex.sourceDayOfWeek})`
                        : ""}
                      {ex.reason ? ` (${ex.reason})` : ""}
                      {outOfRange ? " [Fora do período]" : ""}
                    </span>
                  );
                })}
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
          <div className="flex max-h-[92vh] w-full max-w-2xl min-w-0 flex-col overflow-x-hidden rounded-t-2xl border border-outline bg-surface shadow-elevated sm:rounded-2xl">
            <div className="flex items-center justify-between gap-2 border-b border-outline px-4 py-3.5 sm:px-5 sm:py-4">
              <div className="min-w-0">
                <h2
                  id="schedule-form-title"
                  className="text-base font-semibold text-on-surface sm:text-lg"
                >
                  {dialogMode === "create"
                    ? "Novo Cronograma Cíclico"
                    : "Editar Cronograma Cíclico"}
                </h2>
                <p className="text-xs text-muted">
                  Defina o período início–fim e monte a fila integrada de slots
                  de cada dia da semana.
                </p>
              </div>
              <button
                type="button"
                onClick={() => setDialogOpen(false)}
                aria-label="Fechar formulário"
                className="shrink-0 rounded-full p-1.5 text-muted hover:bg-surface-subtle hover:text-on-surface"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            <form
              onSubmit={handleSubmit}
              noValidate
              className="flex min-w-0 flex-1 flex-col gap-4 overflow-y-auto overflow-x-hidden px-4 py-4 sm:gap-5 sm:px-5"
            >
              {/* Plan + Name */}
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <label className="flex min-w-0 flex-col gap-1 text-xs font-medium text-on-surface-subtle">
                  <span>Plano de Estudos</span>
                  <select
                    value={planId}
                    onChange={(e) => void handlePlanChange(e.target.value)}
                    disabled={dialogMode === "edit"}
                    required
                    className="w-full min-w-0 rounded-lg border border-outline bg-surface px-3 py-2 text-sm text-on-surface focus:border-primary focus:outline-none disabled:opacity-60"
                  >
                    <option value="">Selecione um plano...</option>
                    {plans.map((p) => (
                      <option key={p.id} value={p.id}>
                        {p.title} ({p.targetExam})
                      </option>
                    ))}
                  </select>
                </label>

                <label className="flex min-w-0 flex-col gap-1 text-xs font-medium text-on-surface-subtle">
                  <span>Nome do cronograma</span>
                  <input
                    type="text"
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    placeholder="Ex.: Turno Noite — Núcleo 80/20"
                    maxLength={120}
                    required
                    className="w-full min-w-0 rounded-lg border border-outline bg-surface px-3 py-2 text-sm text-on-surface focus:border-primary focus:outline-none"
                  />
                </label>
              </div>

              {/* Start Date, End Date, Timezone */}
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                <label className="flex min-w-0 flex-col gap-1 text-xs font-medium text-on-surface-subtle">
                  <span>Data de início</span>
                  <input
                    type="date"
                    value={startDate}
                    onChange={(e) => handleStartDateChange(e.target.value)}
                    required
                    className="w-full min-w-0 rounded-lg border border-outline bg-surface px-3 py-2 text-sm text-on-surface tabular-nums focus:border-primary focus:outline-none"
                  />
                </label>

                <label className="flex min-w-0 flex-col gap-1 text-xs font-medium text-on-surface-subtle">
                  <span>Data fim (inclusiva)</span>
                  <input
                    type="date"
                    value={endDate}
                    onChange={(e) => {
                      setEndDateTouched(true);
                      setEndDate(e.target.value);
                    }}
                    required
                    className="w-full min-w-0 rounded-lg border border-outline bg-surface px-3 py-2 text-sm text-on-surface tabular-nums focus:border-primary focus:outline-none"
                  />
                </label>

                <label className="flex min-w-0 flex-col gap-1 text-xs font-medium text-on-surface-subtle">
                  <span>Fuso horário (IANA)</span>
                  <input
                    type="text"
                    value={timezone}
                    onChange={(e) => setTimezone(e.target.value)}
                    required
                    className="w-full min-w-0 rounded-lg border border-outline bg-surface px-3 py-2 font-mono text-xs text-on-surface focus:border-primary focus:outline-none"
                  />
                </label>
              </div>

              {isEndDateInPastInForm && (
                <div
                  role="status"
                  className="flex items-start gap-2 rounded-lg border border-warning/40 bg-warning-container px-3 py-2 text-xs text-warning-on-container"
                >
                  <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>
                    A data fim informada está no passado: ao salvar, o
                    cronograma não terá sessões futuras pendentes, preservando
                    100% do histórico já encerrado.
                  </span>
                </div>
              )}

              {/* Per-Weekday Integrated Slot Queues (Mobile-First 360px Chips) */}
              <div className="flex min-w-0 flex-col gap-3 rounded-xl border border-outline bg-surface-muted/40 p-3 sm:p-3.5">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="min-w-0">
                    <h3 className="text-xs font-semibold text-on-surface tabular-nums">
                      Filas por dia da semana ({totalWeeklySlots} slot(s) na
                      semana)
                    </h3>
                    <p className="text-[11px] text-muted">
                      Dias sem slots ficam indisponíveis automaticamente.
                    </p>
                  </div>

                  {eligibleLowRiskTopics.length > 0 && (
                    <label className="inline-flex cursor-pointer items-center gap-1.5 text-[11px] font-medium text-muted hover:text-on-surface">
                      <input
                        type="checkbox"
                        checked={showLowRiskPicker}
                        onChange={(e) => setShowLowRiskPicker(e.target.checked)}
                        className="h-3.5 w-3.5 rounded border-outline text-primary"
                      />
                      <span>
                        Incluir Baixo Risco ({eligibleLowRiskTopics.length})
                      </span>
                    </label>
                  )}
                </div>

                {/* Horizontally scrollable weekday chip bar (zero page overflow at 360px) */}
                <div
                  role="tablist"
                  aria-label="Selecionar dia da semana"
                  className="flex max-w-full items-center gap-1.5 overflow-x-auto pb-1"
                >
                  {DAYS_OF_WEEK.map((day) => {
                    const count =
                      weekDays.find((wd) => wd.dayOfWeek === day.id)?.slots
                        .length ?? 0;
                    const isActiveTab = activeDayOfWeek === day.id;
                    return (
                      <button
                        key={day.id}
                        type="button"
                        role="tab"
                        aria-selected={isActiveTab}
                        data-testid={`weekday-chip-${day.id}`}
                        onClick={() => {
                          setActiveDayOfWeek(day.id);
                          setCopyMenuOpen(false);
                          setCopyTargetDays([]);
                        }}
                        className={`inline-flex shrink-0 items-center gap-1.5 rounded-full px-2.5 py-1.5 text-xs font-semibold transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary ${
                          isActiveTab
                            ? "bg-primary text-primary-foreground"
                            : count > 0
                              ? "border border-primary/40 bg-primary-container/60 text-primary-on-container"
                              : "border border-outline bg-surface text-muted hover:bg-surface-subtle"
                        }`}
                      >
                        <span>{day.chipLabel}</span>
                        <span
                          className={`inline-flex h-4 min-w-[16px] items-center justify-center rounded-full px-1 font-mono text-[10px] tabular-nums ${
                            isActiveTab
                              ? "bg-primary-foreground/20 text-primary-foreground"
                              : count > 0
                                ? "bg-primary/15 text-primary-on-container"
                                : "bg-surface-subtle text-muted"
                          }`}
                        >
                          {count}
                        </span>
                      </button>
                    );
                  })}
                </div>

                {/* Active Weekday Queue Controls */}
                <div className="flex flex-wrap items-center justify-between gap-2 border-t border-outline pt-2.5">
                  <div className="min-w-0">
                    <span className="text-xs font-semibold text-on-surface">
                      {DAY_META_BY_ID[activeDayOfWeek].label}
                    </span>
                    <span className="ml-2 font-mono text-[11px] text-muted tabular-nums">
                      {activeDayQueue.slots.length === 0
                        ? "(Indisponível)"
                        : `(${activeDayQueue.slots.length}/${MAX_SLOTS_PER_DAY} slots)`}
                    </span>
                  </div>

                  <div className="flex flex-wrap items-center gap-1.5">
                    {activeDayQueue.slots.length > 0 && (
                      <button
                        type="button"
                        onClick={() => {
                          setCopyMenuOpen((v) => !v);
                          setCopyTargetDays([]);
                        }}
                        className="inline-flex items-center gap-1 rounded-lg border border-outline bg-surface px-2.5 py-1.5 text-xs font-medium text-on-surface hover:bg-surface-subtle"
                      >
                        <Copy className="h-3.5 w-3.5" />
                        <span>Copiar para outros dias</span>
                      </button>
                    )}

                    <button
                      type="button"
                      onClick={handleAddSlotToActiveDay}
                      disabled={
                        activeDayQueue.slots.length >= MAX_SLOTS_PER_DAY
                      }
                      className="inline-flex items-center gap-1 rounded-lg bg-primary px-2.5 py-1.5 text-xs font-medium text-primary-foreground hover:opacity-90 disabled:opacity-50"
                    >
                      <Plus className="h-3.5 w-3.5" />
                      <span>Adicionar slot</span>
                    </button>
                  </div>
                </div>

                {/* Multi-day Copy Popover / Panel */}
                {copyMenuOpen && activeDayQueue.slots.length > 0 && (
                  <div
                    data-testid="copy-day-panel"
                    className="flex flex-col gap-2.5 rounded-xl border border-primary/40 bg-surface p-3"
                  >
                    <p className="text-xs font-medium text-on-surface">
                      Copiar os {activeDayQueue.slots.length} slot(s) de{" "}
                      <strong>{DAY_META_BY_ID[activeDayOfWeek].label}</strong>{" "}
                      para:
                    </p>
                    <div className="flex flex-wrap gap-1.5">
                      {DAYS_OF_WEEK.filter((d) => d.id !== activeDayOfWeek).map(
                        (targetDay) => {
                          const checked = copyTargetDays.includes(targetDay.id);
                          return (
                            <button
                              key={targetDay.id}
                              type="button"
                              aria-pressed={checked}
                              data-testid={`copy-target-${targetDay.id}`}
                              onClick={() => toggleCopyTargetDay(targetDay.id)}
                              className={`rounded-full px-2.5 py-1 text-xs font-medium transition-colors ${
                                checked
                                  ? "bg-primary text-primary-foreground"
                                  : "border border-outline bg-surface-muted text-on-surface-subtle hover:bg-surface-subtle"
                              }`}
                            >
                              {targetDay.chipLabel}
                            </button>
                          );
                        }
                      )}
                    </div>
                    <div className="flex flex-wrap items-center justify-end gap-2">
                      <button
                        type="button"
                        onClick={() => {
                          setCopyMenuOpen(false);
                          setCopyTargetDays([]);
                        }}
                        className="rounded-lg border border-outline px-2.5 py-1 text-xs text-muted hover:text-on-surface"
                      >
                        Cancelar
                      </button>
                      <button
                        type="button"
                        disabled={copyTargetDays.length === 0}
                        onClick={handleApplyCopyToDays}
                        className="rounded-lg bg-primary px-3 py-1 text-xs font-medium text-primary-foreground hover:opacity-90 disabled:opacity-50"
                      >
                        Aplicar cópia ({copyTargetDays.length})
                      </button>
                    </div>
                  </div>
                )}

                {/* Active Weekday Slot Rows */}
                {activeDayQueue.slots.length === 0 ? (
                  <div className="rounded-xl border border-dashed border-outline bg-surface/60 p-4 text-center">
                    <p className="text-xs font-medium text-on-surface">
                      Nenhum slot configurado para{" "}
                      {DAY_META_BY_ID[activeDayOfWeek].label}
                    </p>
                    <p className="mt-0.5 text-[11px] text-muted">
                      Este dia não receberá sessões projetadas. Clique em
                      &ldquo;Adicionar slot&rdquo; para incluir horário e
                      tópico.
                    </p>
                  </div>
                ) : (
                  <ol className="flex flex-col gap-2.5">
                    {activeDayQueue.slots.map((slot, idx) => {
                      const slotErr =
                        slotErrorsByKey[`${activeDayOfWeek}:${idx}`] ?? null;
                      const selectedTopic = slot.topicId
                        ? (topicMap.get(slot.topicId) ?? null)
                        : null;
                      const isIneligibleTopic = Boolean(
                        selectedTopic && !selectedTopic.eligibleForProjection
                      );

                      return (
                        <li
                          key={`${activeDayOfWeek}-${idx}`}
                          data-testid={`day-slot-row-${idx}`}
                          className={`flex min-w-0 flex-col gap-2.5 rounded-xl border bg-surface p-3 ${
                            slotErr ? "border-error" : "border-outline"
                          }`}
                        >
                          {/* Slot Header + Reorder/Duplicate/Remove Controls */}
                          <div className="flex flex-wrap items-center justify-between gap-2">
                            <div className="flex flex-wrap items-center gap-1.5">
                              <span className="inline-flex items-center rounded-full bg-primary-container px-2 py-0.5 font-mono text-[11px] font-semibold text-primary-on-container tabular-nums">
                                Slot {idx + 1}
                              </span>
                              {isIneligibleTopic && selectedTopic && (
                                <span className="rounded-full bg-warning-container px-2 py-0.5 text-[10px] font-medium text-warning-on-container">
                                  {selectedTopic.status === "DOMINADO"
                                    ? "Dominado · fora da projeção"
                                    : "Arquivado · fora da projeção"}
                                </span>
                              )}
                            </div>

                            <div className="flex items-center gap-0.5">
                              <button
                                type="button"
                                onClick={() => handleMoveSlot(idx, -1)}
                                disabled={idx === 0}
                                aria-label={`Mover slot ${idx + 1} para cima`}
                                className="rounded p-1 text-muted hover:bg-surface-subtle hover:text-on-surface disabled:opacity-30"
                              >
                                <ArrowUp className="h-3.5 w-3.5" />
                              </button>
                              <button
                                type="button"
                                onClick={() => handleMoveSlot(idx, 1)}
                                disabled={
                                  idx === activeDayQueue.slots.length - 1
                                }
                                aria-label={`Mover slot ${idx + 1} para baixo`}
                                className="rounded p-1 text-muted hover:bg-surface-subtle hover:text-on-surface disabled:opacity-30"
                              >
                                <ArrowDown className="h-3.5 w-3.5" />
                              </button>
                              <button
                                type="button"
                                onClick={() => handleDuplicateSlot(idx)}
                                disabled={
                                  activeDayQueue.slots.length >=
                                  MAX_SLOTS_PER_DAY
                                }
                                title="Duplicar slot"
                                aria-label={`Duplicar slot ${idx + 1}`}
                                className="rounded p-1 text-muted hover:bg-surface-subtle hover:text-primary disabled:opacity-30"
                              >
                                <CopyPlus className="h-3.5 w-3.5" />
                              </button>
                              <button
                                type="button"
                                onClick={() => handleRemoveSlot(idx)}
                                aria-label={`Remover slot ${idx + 1}`}
                                className="rounded p-1 text-muted hover:bg-error-container hover:text-error"
                              >
                                <Trash2 className="h-3.5 w-3.5" />
                              </button>
                            </div>
                          </div>

                          {/* Time Window Inputs (2-col responsive grid for 360px) */}
                          <div className="grid grid-cols-2 gap-2 sm:grid-cols-12 sm:items-end">
                            <label className="flex min-w-0 flex-col gap-1 text-[11px] font-medium text-on-surface-subtle sm:col-span-4">
                              <span>Início</span>
                              <input
                                type="time"
                                aria-label={`Hora de início do slot ${idx + 1}`}
                                value={slot.startTime}
                                onChange={(e) =>
                                  handlePatchSlot(idx, {
                                    startTime: e.target.value,
                                  })
                                }
                                required
                                className="w-full min-w-0 rounded-lg border border-outline bg-surface px-2.5 py-1.5 text-xs text-on-surface tabular-nums focus:border-primary focus:outline-none"
                              />
                            </label>

                            <label className="flex min-w-0 flex-col gap-1 text-[11px] font-medium text-on-surface-subtle sm:col-span-4">
                              <span>Fim</span>
                              <input
                                type="time"
                                aria-label={`Hora de fim do slot ${idx + 1}`}
                                value={slot.endTime}
                                onChange={(e) =>
                                  handlePatchSlot(idx, {
                                    endTime: e.target.value,
                                  })
                                }
                                required
                                className="w-full min-w-0 rounded-lg border border-outline bg-surface px-2.5 py-1.5 text-xs text-on-surface tabular-nums focus:border-primary focus:outline-none"
                              />
                            </label>

                            <label className="col-span-2 inline-flex cursor-pointer items-center gap-1.5 pt-1 text-xs text-on-surface-subtle sm:col-span-4 sm:pb-2">
                              <input
                                type="checkbox"
                                checked={Boolean(slot.crossesMidnight)}
                                onChange={(e) =>
                                  handlePatchSlot(idx, {
                                    crossesMidnight: e.target.checked,
                                  })
                                }
                                className="h-3.5 w-3.5 rounded border-outline text-primary"
                              />
                              <span>Cruza meia-noite (+1d)</span>
                            </label>
                          </div>

                          {/* Integrated Pareto 80/20 Topic Selector */}
                          <label className="flex min-w-0 flex-col gap-1 text-[11px] font-medium text-on-surface-subtle">
                            <span>Conteúdo / Tópico (80/20)</span>
                            <select
                              aria-label={`Tópico do slot ${idx + 1}`}
                              value={slot.topicId}
                              onChange={(e) =>
                                handlePatchSlot(idx, {
                                  topicId: e.target.value,
                                })
                              }
                              required
                              className="w-full min-w-0 rounded-lg border border-outline bg-surface px-2.5 py-1.5 text-xs text-on-surface focus:border-primary focus:outline-none"
                            >
                              <option value="">Selecione o tópico...</option>

                              {isIneligibleTopic && selectedTopic && (
                                <optgroup label="Tópico atual (Inelegível para novas sessões)">
                                  <option value={selectedTopic.id}>
                                    {selectedTopic.subject}:{" "}
                                    {selectedTopic.title} (
                                    {selectedTopic.status === "DOMINADO"
                                      ? "Dominado"
                                      : "Arquivado"}
                                    )
                                  </option>
                                </optgroup>
                              )}

                              <optgroup label="Bloco Principal (80/20)">
                                {eligiblePrincipalTopics.map((t) => (
                                  <option key={t.id} value={t.id}>
                                    {t.subject}: {t.title}
                                  </option>
                                ))}
                              </optgroup>

                              {(showLowRiskPicker ||
                                selectedTopic?.block === "BAIXO_RISCO") &&
                                eligibleLowRiskTopics.length > 0 && (
                                  <optgroup label="Baixo Risco (Opcional)">
                                    {eligibleLowRiskTopics.map((t) => (
                                      <option key={t.id} value={t.id}>
                                        {t.subject}: {t.title}
                                      </option>
                                    ))}
                                  </optgroup>
                                )}
                            </select>
                          </label>

                          {slotErr && (
                            <p
                              role="alert"
                              className="text-[11px] font-medium text-error"
                            >
                              {slotErr}
                            </p>
                          )}
                        </li>
                      );
                    })}
                  </ol>
                )}
              </div>

              {/* Calendar Exceptions (with conditional sourceDayOfWeek & out-of-range badge) */}
              <div className="flex min-w-0 flex-col gap-2.5 rounded-xl border border-outline bg-surface-muted/40 p-3 sm:p-3.5">
                <span className="text-xs font-semibold text-on-surface">
                  Exceções de calendário (folgas ou dias extras)
                </span>
                <div className="grid grid-cols-1 gap-2 sm:grid-cols-12">
                  <input
                    type="date"
                    aria-label="Data da exceção de calendário"
                    value={newExDate}
                    onChange={(e) => setNewExDate(e.target.value)}
                    className="w-full min-w-0 rounded-lg border border-outline bg-surface px-2.5 py-1.5 text-xs text-on-surface tabular-nums sm:col-span-3"
                  />
                  <select
                    aria-label="Tipo de exceção de calendário"
                    value={newExType}
                    onChange={(e) =>
                      setNewExType(e.target.value as CalendarExceptionType)
                    }
                    className="w-full min-w-0 rounded-lg border border-outline bg-surface px-2.5 py-1.5 text-xs text-on-surface sm:col-span-3"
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
                    className="w-full min-w-0 rounded-lg border border-outline bg-surface px-2.5 py-1.5 text-xs text-on-surface sm:col-span-4"
                  />
                  <button
                    type="button"
                    onClick={handleAddException}
                    className="rounded-lg border border-outline bg-surface px-3 py-1.5 text-xs font-medium text-on-surface hover:bg-surface-subtle sm:col-span-2"
                  >
                    Adicionar
                  </button>
                </div>

                {newExType === "AVAILABLE" && (
                  <label className="flex min-w-0 flex-col gap-1 text-[11px] text-on-surface-subtle">
                    <span>
                      {newExNeedsSourceDay
                        ? "Copiar fila de qual dia? (obrigatório: o dia selecionado não possui slots próprios)"
                        : "Copiar fila de outro dia da semana (opcional)"}
                    </span>
                    <select
                      aria-label="Dia de origem para o dia extra"
                      value={newExSourceDay}
                      onChange={(e) =>
                        setNewExSourceDay(e.target.value as DayOfWeekIso | "")
                      }
                      className="w-full min-w-0 rounded-lg border border-outline bg-surface px-2.5 py-1.5 text-xs text-on-surface"
                    >
                      <option value="">
                        {newExNeedsSourceDay
                          ? "Selecione um dia com slots..."
                          : "Usar slots do próprio dia da semana"}
                      </option>
                      {populatedDays.map((dayId) => (
                        <option key={dayId} value={dayId}>
                          {DAY_META_BY_ID[dayId].label}
                        </option>
                      ))}
                    </select>
                  </label>
                )}

                {calendarExceptions.length > 0 && (
                  <div className="flex flex-wrap gap-1.5 pt-1">
                    {calendarExceptions.map((ex) => {
                      const outOfRange =
                        Boolean(startDate && ex.exceptionDate < startDate) ||
                        Boolean(endDate && ex.exceptionDate > endDate);
                      return (
                        <span
                          key={ex.exceptionDate}
                          className="inline-flex max-w-full flex-wrap items-center gap-1.5 rounded-full border border-outline bg-surface px-2.5 py-1 text-[11px] text-on-surface"
                        >
                          <span className="font-mono tabular-nums">
                            {formatDatePtBr(ex.exceptionDate)}
                          </span>
                          <span>·</span>
                          <span>
                            {ex.exceptionType === "BLOCKED" ? "Folga" : "Extra"}
                          </span>
                          {ex.sourceDayOfWeek && (
                            <span className="text-primary">
                              (fila {DAY_META_BY_ID[ex.sourceDayOfWeek].short})
                            </span>
                          )}
                          {ex.reason && (
                            <span className="truncate text-muted">
                              ({ex.reason})
                            </span>
                          )}
                          {outOfRange && (
                            <span className="rounded bg-warning-container px-1.5 py-0.5 text-[10px] font-semibold text-warning-on-container">
                              Fora do período
                            </span>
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
                      );
                    })}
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

              <div className="flex flex-col-reverse gap-2 border-t border-outline pt-3 sm:flex-row sm:items-center sm:justify-end">
                <button
                  type="button"
                  onClick={() => setDialogOpen(false)}
                  disabled={submitting}
                  className="w-full rounded-lg border border-outline bg-surface px-4 py-2 text-sm font-medium text-on-surface hover:bg-surface-subtle sm:w-auto"
                >
                  Cancelar
                </button>
                <button
                  type="submit"
                  disabled={submitting}
                  className="w-full rounded-lg bg-primary px-4 py-2 text-sm font-medium text-primary-foreground hover:opacity-90 disabled:opacity-50 sm:w-auto"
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
