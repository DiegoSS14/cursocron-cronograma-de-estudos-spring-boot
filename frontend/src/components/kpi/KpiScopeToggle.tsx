"use client";

import type { KpiScope } from "@/lib/api/types";

interface KpiScopeToggleProps {
  scope: KpiScope;
  onChange: (scope: KpiScope) => void;
  disabled?: boolean;
}

export function KpiScopeToggle({
  scope,
  onChange,
  disabled = false,
}: KpiScopeToggleProps) {
  return (
    <div
      role="group"
      aria-label="Escopo dos indicadores"
      className="inline-flex p-1 rounded-full bg-surface border border-outline self-start sm:self-auto shrink-0"
    >
      <button
        type="button"
        disabled={disabled}
        aria-pressed={scope === "PRINCIPAL"}
        onClick={() => onChange("PRINCIPAL")}
        className={`px-3 py-1 rounded-full text-xs font-medium transition-colors duration-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary ${
          scope === "PRINCIPAL"
            ? "bg-primary text-primary-foreground"
            : "text-muted hover:text-on-surface"
        }`}
      >
        Bloco Principal (80/20)
      </button>
      <button
        type="button"
        disabled={disabled}
        aria-pressed={scope === "CONSOLIDADO"}
        onClick={() => onChange("CONSOLIDADO")}
        className={`px-3 py-1 rounded-full text-xs font-medium transition-colors duration-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary ${
          scope === "CONSOLIDADO"
            ? "bg-primary text-primary-foreground"
            : "text-muted hover:text-on-surface"
        }`}
      >
        Consolidado
      </button>
    </div>
  );
}
