import Link from "next/link";
import { ArrowRight, Layers } from "lucide-react";

export default function TodayPage() {
  return (
    <section className="flex flex-col gap-6">
      <header className="flex flex-col gap-1">
        <h1 className="text-2xl font-semibold tracking-tight text-on-canvas">
          Hoje — Execução Diária
        </h1>
        <p className="text-sm text-muted">
          Configure seu Plano Pareto 80/20 e seus cronogramas cíclicos para
          iniciar a execução diária guiada.
        </p>
      </header>

      <div className="pareto-principal-card rounded-lg p-6 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-start gap-3">
          <div className="w-10 h-10 rounded-md bg-primary-container text-primary-on-container flex items-center justify-center shrink-0">
            <Layers className="w-5 h-5" aria-hidden="true" />
          </div>
          <div className="flex flex-col gap-1">
            <h2 className="text-base font-semibold text-on-surface">
              Comece estruturando seu Plano Pareto 80/20
            </h2>
            <p className="text-sm text-muted">
              Separe os tópicos de alto impacto no Bloco Principal e mantenha
              assuntos acessórios em Baixo Risco.
            </p>
          </div>
        </div>
        <Link
          href="/plans"
          className="inline-flex items-center justify-center gap-2 px-4 py-2.5 rounded-full bg-primary text-primary-foreground text-sm font-medium hover:opacity-90 transition-opacity shrink-0"
        >
          <span>Abrir Plano Pareto</span>
          <ArrowRight className="w-4 h-4" aria-hidden="true" />
        </Link>
      </div>
    </section>
  );
}
