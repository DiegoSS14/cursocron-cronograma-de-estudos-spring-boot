import { describe, expect, it, vi } from "vitest";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import {
  normalizeWeekDaysForForm,
  ScheduleManagerPanel,
} from "@/components/calendar/ScheduleManagerPanel";
import type {
  CyclicScheduleDetailResponse,
  CyclicScheduleResponse,
  StudyPlanDetailResponse,
  StudyPlanSummaryResponse,
} from "@/lib/api/types";
import { addDaysIso } from "@/lib/validation/scheduleSchemas";

const PLAN_ID = "11111111-1111-1111-1111-111111111111";
const SCHEDULE_ID = "22222222-2222-2222-2222-222222222222";
const TOPIC_PRINCIPAL_1 = "33333333-3333-3333-3333-333333333331";
const TOPIC_PRINCIPAL_2 = "33333333-3333-3333-3333-333333333332";
const TOPIC_LOW_RISK = "44444444-4444-4444-4444-444444444444";
const TOPIC_DOMINATED = "55555555-5555-5555-5555-555555555555";

const samplePlanSummary: StudyPlanSummaryResponse = {
  id: PLAN_ID,
  title: "Auditor Fiscal",
  targetExam: "CEBRASPE",
  status: "ATIVO",
  origin: "MANUAL",
  createdAt: "2026-12-01T12:00:00Z",
  principalTopicsCount: 2,
  lowRiskTopicsCount: 1,
};

const samplePlanDetail: StudyPlanDetailResponse = {
  ...samplePlanSummary,
  kpis: {
    planId: PLAN_ID,
    scope: "PRINCIPAL",
    metaTotalQuestoes: 200,
    questoesRealizadas: 0,
    progressoGeralPercent: 0,
    mediaAcertosPercent: 0,
    hasAnsweredQuestions: false,
  },
  principalTopics: [
    {
      id: TOPIC_PRINCIPAL_1,
      planId: PLAN_ID,
      block: "PRINCIPAL",
      subject: "Direito Constitucional",
      title: "Direitos Fundamentais",
      priority: "ALTA",
      displayOrder: 0,
      recommendedAction: "30 questões",
      questionGoal: 100,
      status: "EM_ANDAMENTO",
      archived: false,
      questionsDone: 0,
      questionsCorrect: 0,
      accuracyPercent: 0,
      hasAnsweredQuestions: false,
      hasExecutionHistory: false,
    },
    {
      id: TOPIC_PRINCIPAL_2,
      planId: PLAN_ID,
      block: "PRINCIPAL",
      subject: "Direito Administrativo",
      title: "Atos Administrativos",
      priority: "ALTA",
      displayOrder: 1,
      recommendedAction: "25 questões",
      questionGoal: 100,
      status: "NAO_INICIADO",
      archived: false,
      questionsDone: 0,
      questionsCorrect: 0,
      accuracyPercent: 0,
      hasAnsweredQuestions: false,
      hasExecutionHistory: false,
    },
  ],
  lowRiskTopics: [
    {
      id: TOPIC_LOW_RISK,
      planId: PLAN_ID,
      block: "BAIXO_RISCO",
      subject: "Atualidades",
      title: "Economia Digital",
      priority: "BAIXA",
      displayOrder: 0,
      recommendedAction: "Consulta rápida",
      questionGoal: 20,
      status: "NAO_INICIADO",
      archived: false,
      questionsDone: 0,
      questionsCorrect: 0,
      accuracyPercent: 0,
      hasAnsweredQuestions: false,
      hasExecutionHistory: false,
    },
  ],
};

describe("ScheduleManagerPanel", () => {
  it("normalizes sparse migrated weekDays responses into all 7 ISO weekday tabs (US4)", () => {
    const normalized = normalizeWeekDaysForForm([
      {
        dayOfWeek: "SATURDAY",
        slots: [
          {
            position: 0,
            startTime: "08:00",
            endTime: "09:30",
            crossesMidnight: false,
            topic: {
              id: TOPIC_PRINCIPAL_1,
              subject: "Direito Constitucional",
              title: "Direitos Fundamentais",
              block: "PRINCIPAL",
              priority: "ALTA",
              status: "EM_ANDAMENTO",
              eligibleForProjection: true,
            },
          },
        ],
      },
    ]);

    expect(normalized).toHaveLength(7);
    expect(normalized.map((w) => w.dayOfWeek)).toEqual([
      "MONDAY",
      "TUESDAY",
      "WEDNESDAY",
      "THURSDAY",
      "FRIDAY",
      "SATURDAY",
      "SUNDAY",
    ]);
    expect(normalized[5].slots).toHaveLength(1);
    expect(normalized[0].slots).toHaveLength(0);
  });

  it("defaults endDate to startDate + 28 days, supports weekday chip switching, integrated slot creation, and multi-day copy in 360px-safe containers", async () => {
    const user = userEvent.setup();
    const onCreateSchedule = vi.fn().mockResolvedValue(undefined);
    const onEnsurePlanDetail = vi.fn().mockResolvedValue(samplePlanDetail);

    render(
      <ScheduleManagerPanel
        plans={[samplePlanSummary]}
        planDetailsById={{ [PLAN_ID]: samplePlanDetail }}
        onEnsurePlanDetail={onEnsurePlanDetail}
        schedules={[]}
        selectedScheduleDetail={null}
        selectedScheduleId={null}
        onSelectSchedule={vi.fn()}
        onCreateSchedule={onCreateSchedule}
        onUpdateSchedule={vi.fn()}
        onChangeStatus={vi.fn()}
        onDeleteSchedule={vi.fn()}
        busyScheduleId={null}
      />
    );

    await user.click(screen.getByRole("button", { name: /Novo/i }));

    const dialog = screen.getByRole("dialog");
    // Verify 360px overflow-safe layout classes on modal container and weekday tablist
    expect(dialog.firstElementChild?.className).toContain("overflow-x-hidden");
    const weekdayTablist = screen.getByRole("tablist", {
      name: /Selecionar dia da semana/i,
    });
    expect(weekdayTablist.className).toContain("overflow-x-auto");

    const startInput = screen.getByLabelText(
      /Data de início/i
    ) as HTMLInputElement;
    const endInput = screen.getByLabelText(
      /Data fim \(inclusiva\)/i
    ) as HTMLInputElement;

    expect(endInput.value).toBe(addDaysIso(startInput.value, 28));

    // Fill schedule name
    await user.type(
      screen.getByLabelText(/Nome do cronograma/i),
      "Rotina Semanal 80/20"
    );

    // Monday is active by default -> add 1 integrated slot
    await user.click(screen.getByRole("button", { name: /Adicionar slot/i }));

    const mondaySlotRow = screen.getByTestId("day-slot-row-0");
    const topicSelect = within(mondaySlotRow).getByLabelText(
      /Tópico do slot 1/i
    ) as HTMLSelectElement;
    expect(topicSelect.value).toBe(TOPIC_PRINCIPAL_1);

    // Copy Monday's queue to Tuesday and Wednesday in one action
    await user.click(
      screen.getByRole("button", { name: /Copiar para outros dias/i })
    );
    await user.click(screen.getByTestId("copy-target-TUESDAY"));
    await user.click(screen.getByTestId("copy-target-WEDNESDAY"));
    await user.click(
      screen.getByRole("button", { name: /Aplicar cópia \(2\)/i })
    );

    // Switch to Saturday chip and add 2 slots
    await user.click(screen.getByTestId("weekday-chip-SATURDAY"));
    await user.click(screen.getByRole("button", { name: /Adicionar slot/i }));
    await user.click(screen.getByRole("button", { name: /Adicionar slot/i }));

    const satSecondSlotTopic = screen.getByLabelText(
      /Tópico do slot 2/i
    ) as HTMLSelectElement;
    await user.selectOptions(satSecondSlotTopic, TOPIC_PRINCIPAL_2);

    // Submit form and assert payload
    await user.click(
      screen.getByRole("button", { name: /Criar e projetar ciclo/i })
    );

    expect(onCreateSchedule).toHaveBeenCalledTimes(1);
    const submitted = onCreateSchedule.mock.calls[0][0];
    expect(submitted.name).toBe("Rotina Semanal 80/20");
    expect(submitted.endDate).toBe(addDaysIso(submitted.startDate, 28));
    expect(submitted.weekDays).toHaveLength(7);

    const byDay = Object.fromEntries(
      submitted.weekDays.map((wd: { dayOfWeek: string; slots: unknown[] }) => [
        wd.dayOfWeek,
        wd.slots,
      ])
    );
    expect(byDay.MONDAY).toHaveLength(1);
    expect(byDay.TUESDAY).toHaveLength(1);
    expect(byDay.WEDNESDAY).toHaveLength(1);
    expect(byDay.THURSDAY).toHaveLength(0);
    expect(byDay.FRIDAY).toHaveLength(0);
    expect(byDay.SATURDAY).toHaveLength(2);
    expect(byDay.SUNDAY).toHaveLength(0);
  });

  it("hydrates migrated schedules in edit mode preserving DOMINADO topics with visual ineligibility badges", async () => {
    const user = userEvent.setup();
    const summary: CyclicScheduleResponse = {
      id: SCHEDULE_ID,
      planId: PLAN_ID,
      planTitle: "Auditor Fiscal",
      name: "Cronograma Migrado V4",
      status: "ATIVO",
      startDate: "2026-12-15",
      endDate: "2027-01-15",
      timezone: "America/Sao_Paulo",
      weeklySlotsCount: 1,
      warnings: [],
    };
    const detail: CyclicScheduleDetailResponse = {
      ...summary,
      weekDays: [
        {
          dayOfWeek: "WEDNESDAY",
          slots: [
            {
              position: 0,
              startTime: "19:00",
              endTime: "20:30",
              crossesMidnight: false,
              topic: {
                id: TOPIC_DOMINATED,
                subject: "Contabilidade",
                title: "Balanço Patrimonial",
                block: "PRINCIPAL",
                priority: "ALTA",
                status: "DOMINADO",
                eligibleForProjection: false,
              },
            },
          ],
        },
      ],
      calendarExceptions: [],
    };

    render(
      <ScheduleManagerPanel
        plans={[samplePlanSummary]}
        planDetailsById={{ [PLAN_ID]: samplePlanDetail }}
        onEnsurePlanDetail={vi.fn().mockResolvedValue(samplePlanDetail)}
        schedules={[summary]}
        selectedScheduleDetail={detail}
        selectedScheduleId={SCHEDULE_ID}
        onSelectSchedule={vi.fn()}
        onCreateSchedule={vi.fn()}
        onUpdateSchedule={vi.fn()}
        onChangeStatus={vi.fn()}
        onDeleteSchedule={vi.fn()}
        busyScheduleId={null}
      />
    );

    // Summary card shows period range and weekly slots count
    expect(screen.getByText(/1 slot\(s\)\/semana/i)).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: /Editar ciclo/i }));

    // Opens directly on Wednesday (first populated day) with all 7 weekday tabs available
    expect(screen.getByTestId("weekday-chip-MONDAY")).toBeInTheDocument();
    expect(screen.getByTestId("weekday-chip-SUNDAY")).toBeInTheDocument();
    expect(
      screen.getByText(/Dominado · fora da projeção/i)
    ).toBeInTheDocument();
    expect(
      (screen.getByLabelText(/Tópico do slot 1/i) as HTMLSelectElement).value
    ).toBe(TOPIC_DOMINATED);
  });
});
