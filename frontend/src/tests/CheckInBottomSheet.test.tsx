import { describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { CheckInBottomSheet } from "@/components/today/CheckInBottomSheet";
import type { ScheduledSessionResponse } from "@/lib/api/types";

function buildSession(
  overrides: Partial<ScheduledSessionResponse> = {}
): ScheduledSessionResponse {
  // Build local-timezone timestamps so local date/time input formatting is deterministic
  const start = new Date(2026, 11, 15, 19, 0, 0);
  const end = new Date(2026, 11, 15, 20, 30, 0);

  return {
    id: "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa",
    planId: "11111111-1111-1111-1111-111111111111",
    scheduleId: "22222222-2222-2222-2222-222222222222",
    scheduleName: "Turno Noturno — Núcleo 80/20",
    topicId: "33333333-3333-3333-3333-333333333333",
    subject: "Direito Constitucional",
    topicTitle: "Direitos e Garantias Fundamentais",
    block: "PRINCIPAL",
    priority: "ALTA",
    recommendedAction: "Resolver 30 questões FCC + jurisprudência STF",
    topicStatus: "NAO_INICIADO",
    questionGoal: 100,
    topicQuestionsDone: 0,
    topicQuestionsCorrect: 0,
    topicAccuracyPercent: 0,
    scheduledDate: "2026-12-15",
    plannedStartAt: start.toISOString(),
    plannedEndAt: end.toISOString(),
    cycleRound: 1,
    isReabsorbed: false,
    status: "PENDENTE",
    hasTimeConflict: false,
    conflictingSessionIds: [],
    recentExecutions: [],
    ...overrides,
  };
}

describe("CheckInBottomSheet", () => {
  it("pre-fills session period, accepts 0 questions for theory/review without NaN, and completes in <= 3 interactions", async () => {
    const user = userEvent.setup();
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    const onClose = vi.fn();
    const session = buildSession();

    const { container } = render(
      <CheckInBottomSheet
        open={true}
        session={session}
        submitting={false}
        serverError={null}
        onClose={onClose}
        onSubmit={onSubmit}
      />
    );

    expect(
      screen.getByRole("heading", { name: "Registrar Estudo" })
    ).toBeInTheDocument();

    // Pre-filled period inputs match plannedStartAt / plannedEndAt
    expect(screen.getByLabelText("Data efetiva de início")).toHaveValue(
      "2026-12-15"
    );
    expect(screen.getByLabelText("Hora efetiva de início")).toHaveValue(
      "19:00"
    );
    expect(screen.getByLabelText("Data efetiva de fim")).toHaveValue(
      "2026-12-15"
    );
    expect(screen.getByLabelText("Hora efetiva de fim")).toHaveValue("20:30");

    // 0 questions default -> neutral theory/review label, never NaN
    const preview = screen.getByTestId("checkin-accuracy-preview");
    expect(preview).toHaveTextContent("Teoria / Revisão (0q)");
    expect(preview.className).toContain("tabular-nums");
    expect(container.textContent).not.toContain("NaN");

    // EM_ANDAMENTO pre-selected by default -> single click confirms (<= 3 interactions)
    expect(
      screen.getByRole("button", { name: "Em andamento" })
    ).toHaveAttribute("aria-pressed", "true");

    await user.click(
      screen.getByRole("button", { name: /Confirmar e Atualizar KPIs/i })
    );

    expect(onSubmit).toHaveBeenCalledTimes(1);
    expect(onSubmit).toHaveBeenCalledWith(
      session.id,
      expect.objectContaining({
        questionsDone: 0,
        questionsCorrect: 0,
        resultingTopicStatus: "EM_ANDAMENTO",
      })
    );
  });

  it("shows live accuracy preview in pt-BR and allows switching status to DOMINADO within 3 interactions", async () => {
    const user = userEvent.setup();
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    const session = buildSession();

    render(
      <CheckInBottomSheet
        open={true}
        session={session}
        submitting={false}
        serverError={null}
        onClose={vi.fn()}
        onSubmit={onSubmit}
      />
    );

    const doneInput = screen.getByLabelText("Questões Feitas");
    const correctInput = screen.getByLabelText("Questões Certas");

    // Interaction 1: fill questionsDone
    fireEvent.change(doneInput, { target: { value: "30" } });
    // Interaction 2: fill questionsCorrect
    fireEvent.change(correctInput, { target: { value: "24" } });

    expect(screen.getByTestId("checkin-accuracy-preview")).toHaveTextContent(
      "80,0%"
    );

    // Optional status change to DOMINADO
    const dominatedPill = screen.getByRole("button", { name: /Dominado/i });
    await user.click(dominatedPill);
    expect(dominatedPill).toHaveAttribute("aria-pressed", "true");

    // Interaction 3: confirm
    await user.click(
      screen.getByRole("button", { name: /Confirmar e Atualizar KPIs/i })
    );

    expect(onSubmit).toHaveBeenCalledTimes(1);
    expect(onSubmit).toHaveBeenCalledWith(
      session.id,
      expect.objectContaining({
        questionsDone: 30,
        questionsCorrect: 24,
        resultingTopicStatus: "DOMINADO",
      })
    );
  });

  it("immediately blocks submission when questionsCorrect exceeds questionsDone", async () => {
    const user = userEvent.setup();
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    const session = buildSession();

    render(
      <CheckInBottomSheet
        open={true}
        session={session}
        submitting={false}
        serverError={null}
        onClose={vi.fn()}
        onSubmit={onSubmit}
      />
    );

    fireEvent.change(screen.getByLabelText("Questões Feitas"), {
      target: { value: "10" },
    });
    fireEvent.change(screen.getByLabelText("Questões Certas"), {
      target: { value: "15" },
    });

    expect(screen.getByTestId("checkin-accuracy-preview")).toHaveTextContent(
      "Inválido"
    );
    expect(screen.getByRole("alert")).toHaveTextContent(
      "Os acertos não podem exceder as questões feitas."
    );

    const submitBtn = screen.getByRole("button", {
      name: /Confirmar e Atualizar KPIs/i,
    });
    expect(submitBtn).toBeDisabled();
    await user.click(submitBtn);
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("immediately blocks submission when actualEndAt is not after actualStartAt", async () => {
    const user = userEvent.setup();
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    const session = buildSession();

    render(
      <CheckInBottomSheet
        open={true}
        session={session}
        submitting={false}
        serverError={null}
        onClose={vi.fn()}
        onSubmit={onSubmit}
      />
    );

    const endTimeInput = screen.getByLabelText("Hora efetiva de fim");
    const submitBtn = screen.getByRole("button", {
      name: /Confirmar e Atualizar KPIs/i,
    });

    // Equal to startTime (19:00 == 19:00)
    fireEvent.change(endTimeInput, { target: { value: "19:00" } });
    expect(screen.getByRole("alert")).toHaveTextContent(
      "A data/hora de fim deve ser posterior à data/hora de início."
    );
    expect(submitBtn).toBeDisabled();

    // Earlier than startTime (18:30 < 19:00)
    fireEvent.change(endTimeInput, { target: { value: "18:30" } });
    expect(screen.getByRole("alert")).toHaveTextContent(
      "A data/hora de fim deve ser posterior à data/hora de início."
    );
    expect(submitBtn).toBeDisabled();

    await user.click(submitBtn);
    expect(onSubmit).not.toHaveBeenCalled();
  });
});
