import { describe, expect, it, vi } from "vitest";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { KpiHeaderGrid } from "@/components/kpi/KpiHeaderGrid";
import { KpiScopeToggle } from "@/components/kpi/KpiScopeToggle";
import type { PlanKpisResponse } from "@/lib/api/types";

describe("KpiHeaderGrid & KpiScopeToggle", () => {
  it("renders all 4 KPIs in pt-BR with tabular-nums, explicit Principal badge, and zero editable inputs", () => {
    const kpis: PlanKpisResponse = {
      planId: "11111111-1111-1111-1111-111111111111",
      scope: "PRINCIPAL",
      metaTotalQuestoes: 1200,
      questoesRealizadas: 485,
      progressoGeralPercent: 40.4,
      mediaAcertosPercent: 78.5,
      hasAnsweredQuestions: true,
    };

    const { container } = render(<KpiHeaderGrid kpis={kpis} />);

    expect(screen.getByTestId("kpi-scope-badge")).toHaveTextContent(
      "Bloco Principal (80/20)"
    );

    const metaEl = screen.getByTestId("kpi-meta-total");
    const doneEl = screen.getByTestId("kpi-questoes-realizadas");
    const progressEl = screen.getByTestId("kpi-progresso-geral");
    const accuracyEl = screen.getByTestId("kpi-media-acertos");

    expect(metaEl).toHaveTextContent("1.200 questões");
    expect(doneEl).toHaveTextContent("485 feitas");
    expect(progressEl).toHaveTextContent("40,4%");
    expect(accuracyEl).toHaveTextContent("78,5%");

    for (const el of [metaEl, doneEl, progressEl, accuracyEl]) {
      expect(el.className).toContain("tabular-nums");
    }

    // Constitutional Principle IV: KPIs must never be manually editable
    expect(container.querySelectorAll("input, textarea")).toHaveLength(0);
    expect(container.textContent).not.toContain("NaN");
  });

  it("switches to Consolidado scope explicitly when toggled", async () => {
    const user = userEvent.setup();
    const onChange = vi.fn();

    const { rerender } = render(
      <div>
        <KpiScopeToggle scope="PRINCIPAL" onChange={onChange} />
        <KpiHeaderGrid
          kpis={{
            planId: "11111111-1111-1111-1111-111111111111",
            scope: "PRINCIPAL",
            metaTotalQuestoes: 200,
            questoesRealizadas: 100,
            progressoGeralPercent: 50.0,
            mediaAcertosPercent: 80.0,
            hasAnsweredQuestions: true,
          }}
        />
      </div>
    );

    const principalBtn = screen.getByRole("button", {
      name: "Bloco Principal (80/20)",
    });
    const consolidatedBtn = screen.getByRole("button", {
      name: "Consolidado",
    });

    expect(principalBtn).toHaveAttribute("aria-pressed", "true");
    expect(consolidatedBtn).toHaveAttribute("aria-pressed", "false");

    await user.click(consolidatedBtn);
    expect(onChange).toHaveBeenCalledWith("CONSOLIDADO");

    rerender(
      <div>
        <KpiScopeToggle scope="CONSOLIDADO" onChange={onChange} />
        <KpiHeaderGrid
          kpis={{
            planId: "11111111-1111-1111-1111-111111111111",
            scope: "CONSOLIDADO",
            metaTotalQuestoes: 250,
            questoesRealizadas: 150,
            progressoGeralPercent: 60.0,
            mediaAcertosPercent: 82.0,
            hasAnsweredQuestions: true,
          }}
        />
      </div>
    );

    expect(screen.getByTestId("kpi-scope-badge")).toHaveTextContent(
      "Consolidado"
    );
    expect(screen.getByTestId("kpi-meta-total")).toHaveTextContent(
      "250 questões"
    );
    expect(screen.getByTestId("kpi-questoes-realizadas")).toHaveTextContent(
      "150 feitas"
    );
    expect(screen.getByTestId("kpi-progresso-geral")).toHaveTextContent(
      "60,0%"
    );
    expect(screen.getByTestId("kpi-media-acertos")).toHaveTextContent("82,0%");
  });

  it("renders safe zero and neutral values without NaN when plan has zero goal and zero questions", () => {
    const emptyKpis: PlanKpisResponse = {
      planId: "22222222-2222-2222-2222-222222222222",
      scope: "PRINCIPAL",
      metaTotalQuestoes: 0,
      questoesRealizadas: 0,
      progressoGeralPercent: 0,
      mediaAcertosPercent: 0,
      hasAnsweredQuestions: false,
    };

    const { container } = render(<KpiHeaderGrid kpis={emptyKpis} />);

    expect(screen.getByTestId("kpi-meta-total")).toHaveTextContent(
      "0 questões"
    );
    expect(screen.getByTestId("kpi-questoes-realizadas")).toHaveTextContent(
      "0 feitas"
    );
    expect(screen.getByTestId("kpi-progresso-geral")).toHaveTextContent("0,0%");
    expect(screen.getByTestId("kpi-media-acertos")).toHaveTextContent("—");
    expect(container.textContent).not.toContain("NaN");
    expect(container.textContent).not.toContain("Infinity");
  });
});
