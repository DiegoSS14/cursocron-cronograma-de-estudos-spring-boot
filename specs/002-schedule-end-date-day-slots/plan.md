# Implementation Plan: Data Fim do Cronograma e Slots por Dia da Semana

**Branch**: `002-schedule-end-date-day-slots` | **Date**: 2026-12-15 | **Spec**: [spec.md](./spec.md)
**Input**: Feature specification from `/specs/002-schedule-end-date-day-slots/spec.md`

## Summary

Corrigir o bug em que o cronograma cíclico ocupa o calendário indefinidamente e redesenhar a configuração de slots para um modelo semanal fixo por dia:

1. **Limite rígido por `endDate` (FR-001..008)**: substituir `projectionHorizonDays` por `endDate` obrigatório (`startDate ≤ endDate ≤ startDate + 1 ano`, sugestão padrão +28 dias). Remover a extensão preguiçosa em `listSessions` e `TodayDashboardService`; projetar de forma determinística todo o intervalo `[âncora, endDate]` no salvamento e limitar `AvailableSlotTimeline` a `endDate`.
2. **Slots integrados por dia da semana (FR-009..018)**: substituir `availableDaysMask`, `slotsPerDay`, `slotWindows` e `cycleSlots` por `schedule_day_slots` (`dayOfWeek`, `position`, `startTime`, `endTime`, `crossesMidnight`, `topicId`), operando como modelo semanal fixo (Opção B).
3. **Estratégias e migração preservando histórico (FR-019..022)**: limitar `PUSH_QUEUE` e `REABSORB_CIRCULAR` a `endDate` (reportando `unplacedCount` / `noSlotAvailable`), adicionar `sourceDayOfWeek` para exceções `AVAILABLE` em dias sem slots e converter cronogramas existentes via Flyway `V4__schedule_end_date_and_day_slots.sql` sem tocar em sessões encerradas.

## Technical Context

**Language/Version**: Back-end: Java 25 (LTS); Front-end: TypeScript 5.x (strict) sobre Node.js 22 (LTS)  
**Primary Dependencies**: Spring Boot 3.x (Web, Validation, Data JPA), Flyway, PostgreSQL Driver; Next.js 15 (App Router), React 19, Zod 3.24, React Hook Form  
**Storage**: PostgreSQL 16 com migrações Flyway (`ddl-auto=validate`); nova migração `V4__schedule_end_date_and_day_slots.sql`; `study_execution_logs` permanece imutável  
**Testing**: Back-end: JUnit 5 + Testcontainers (PostgreSQL); Front-end: Vitest + React Testing Library  
**Target Platform**: Web responsiva mobile-first (360 px+ sem scroll horizontal) + API REST containerizada  
**Project Type**: Web application full-stack (`backend/` + `frontend/`)  
**Performance Goals**: Projeção de 1 ano (≤ 4.380 sessões/cronograma) em < 300 ms no save; `GET /sessions` somente leitura em < 100 ms p95  
**Constraints**: Imutabilidade absoluta de sessões encerradas (`CONCLUIDO` / `NAO_CONCLUIDO`) e `study_execution_logs`; projeção 100% determinística; operável em 360 px de largura  
**Scale/Scope**: Uso individual, múltiplos cronogramas ativos simultâneos, horizonte máximo de 1 ano por cronograma

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Princípio | Pré-pesquisa | Pós-design | Evidência |
|-----------|--------------|------------|-----------|
| I. Separação origem do plano × execução | PASS | PASS | `StudyPlan` e `StudyTopic` intocados; `DaySlot` referencia apenas `topicId`. |
| II. Hierarquia Pareto 80/20 | PASS | PASS | Seletor de tópico por slot lista Bloco Principal por padrão com toggle opcional para Baixo Risco (FR-012). |
| III. Integridade do ciclo e resiliência | PASS | PASS | As 3 estratégias permanecem determinísticas e limitadas a `endDate`; sessões encerradas e `study_execution_logs` intocados. |
| IV. Métricas determinísticas | PASS | PASS | Nenhuma fórmula de KPI ou log histórico alterado. |
| V. MVP enxuto e mobile-first | PASS | PASS | Remove 3 conceitos redundantes (`projectionHorizonDays`, `slotsPerDay`, janelas separadas); UI por chips de dia validada para 360 px. |

## Project Structure

### Documentation (this feature)

```text
specs/002-schedule-end-date-day-slots/
├── plan.md              # Este plano
├── research.md          # Decisões R1–R8 (causa-raiz, modelo fixo, estratégias, migração V4)
├── data-model.md        # CyclicSchedule, DaySlot, exceções e transições de edição
├── quickstart.md        # Comandos e cenários de validação ponta a ponta
├── contracts/
│   └── schedules-api.md # Delta REST sobre /schedules e /sessions
└── tasks.md             # Fase seguinte (/speckit-tasks)
```

### Source Code (arquivos impactados)

```text
backend/
├── src/main/resources/db/migration/
│   └── V4__schedule_end_date_and_day_slots.sql          # NOVO: migração schema + dados + limpeza PENDENTE > end_date
├── src/main/java/com/cursocron/
│   ├── domain/model/
│   │   ├── CyclicSchedule.java                          # endDate + daySlots; remove mask/slotsPerDay/horizon/windows/cycleSlots
│   │   ├── DaySlot.java                                 # NOVO (substitui ScheduleSlotWindow + CycleSlot)
│   │   └── ScheduleCalendarException.java               # + sourceDayOfWeek
│   ├── domain/schedule/
│   │   ├── AvailableSlotTimeline.java                   # slots por dia + clamp em schedule.endDate()
│   │   ├── DefaultCyclicScheduleEngine.java             # projeção modelo fixo; PUSH_QUEUE/REABSORB limitados a endDate
│   │   └── RescheduleOutcome.java                       # + unplacedCount, noSlotAvailable
│   ├── application/
│   │   ├── port/ScheduledSessionRepositoryPort.java     # + deletePendingByScheduleIdAfterDate
│   │   └── usecase/
│   │       ├── CyclicScheduleManagementService.java     # remove extendActiveSchedulesUpTo; diff só-endDate vs reprojeção
│   │       └── TodayDashboardService.java               # remove chamada a extendActiveSchedulesUpTo
│   ├── infrastructure/persistence/                      # JpaEntity, SpringDataRepository e Mapper para schedule_day_slots
│   └── interfaces/rest/                                 # ScheduleController + DTOs (weekDays, endDate, warnings)
└── src/test/java/com/cursocron/
    ├── domain/schedule/                                 # Atualiza testes do motor e das 3 estratégias
    └── integration/                                     # + ScheduleEndDateIntegrationTest, V4MigrationIntegrationTest

frontend/
└── src/
    ├── lib/api/schedules.ts                             # Tipos e payloads com endDate + weekDays
    ├── lib/validation/scheduleSchemas.ts                # Zod: endDate (≤ 1 ano), sobreposição por dia, sourceDayOfWeek
    └── components/calendar/
        ├── ScheduleManagerPanel.tsx                     # Campo Data Fim (+28d padrão), chips Seg–Dom, slots integrados, Copiar dia
        └── CalendarAgendaView.tsx                       # Exibe período início–fim e avisos de reagendamento no limite
```

**Structure Decision**: Mantida a arquitetura hexagonal existente no `backend/` e os módulos de calendário no `frontend/`, alterando apenas o agregado `CyclicSchedule`, seu motor de projeção, a migração Flyway `V4` e o formulário/validação de cronogramas.

## Implementation Sequence (Resumo Enxuto)

1. **Banco & Persistência (`V4`)**: criar `schedule_day_slots`, adicionar `cyclic_schedules.end_date` e `schedule_calendar_exceptions.source_day_of_week`, migrar cronogramas existentes, apagar `PENDENTE` > `end_date` e remover tabelas/colunas legadas; atualizar entidades JPA e mappers.
2. **Domínio & Motor**: introduzir `DaySlot`, validar não-sobreposição e intervalo `startDate..endDate` (máx. 1 ano), adaptar `AvailableSlotTimeline` e `DefaultCyclicScheduleEngine` ao modelo semanal fixo e limitar `PUSH_QUEUE` / `REABSORB_CIRCULAR` a `endDate`.
3. **Aplicação & API REST**: remover `extendActiveSchedulesUpTo` (corrigindo o bug de raiz), implementar delta de `endDate` (antecipar apaga `PENDENTE > newEnd`; estender projeta `(oldEnd, newEnd]`), atualizar DTOs/OpenAPI e avisos (`END_DATE_IN_PAST`, `unplacedCount`, `noSlotAvailable`).
4. **Front-end Mobile-First**: atualizar `scheduleSchemas.ts`, `schedules.ts` e `ScheduleManagerPanel.tsx` com `endDate` (+28 dias padrão), abas/chips por dia da semana, slot integrado (horário + cruza meia-noite + tópico 80/20), ação "Copiar para outros dias" e listagem `início – fim`.
5. **Verificação**: suíte JUnit/Testcontainers (incluindo migração `V4` e navegação 12 meses à frente sem sessões pós-`endDate`) + Vitest/typecheck + validação responsiva em 360 px.

## Complexity Tracking

Nenhuma violação constitucional identificada.
