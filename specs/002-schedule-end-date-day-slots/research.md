# Research: Data Fim do Cronograma e Slots por Dia da Semana

**Feature**: `002-schedule-end-date-day-slots` | **Date**: 2026-12-15

## R1. Causa-raiz do bug do "Horizonte"

- **Achado**: `CyclicScheduleManagementService.listSessions()` chama `extendActiveSchedulesUpTo(to, …)` a cada consulta do calendário. O método projeta de `maxScheduledDate + 1` até `max(requestedTo, extendFrom + projectionHorizonDays)`. `TodayDashboardService` faz o mesmo (lookahead). Logo, `projectionHorizonDays` é uma janela renovável, nunca um limite. `reprojectFromAnchor()` ainda preserva o maior `maxScheduledDate` já atingido.
- **Decision**: remover a extensão preguiçosa (`extendActiveSchedulesUpTo` e chamada em `TodayDashboardService`). A projeção passa a ser **completa e limitada** em `[âncora, endDate]` no momento do save. `AvailableSlotTimeline` faz *clamp* em `endDate`, garantindo o limite em todos os caminhos (projeção, Empurrar fila, Reabsorver).
- **Rationale**: limite de 1 ano × máx. 12 slots/dia ⇒ ≤ ~4.400 linhas por cronograma; volume trivial para uso individual. Elimina escrita em endpoint de leitura (GET com efeito colateral).
- **Alternatives considered**: manter extensão preguiçosa limitada a `endDate` — rejeitada: mantém complexidade e efeito colateral em leitura sem ganho real.

## R2. Semântica da fila diária (clarificação US3-4)

- **Decision**: **Opção B – modelo semanal fixo**. Cada slot de um dia da semana tem tópico fixo; toda ocorrência daquele dia gera a mesma sessão (mesmo horário, mesmo tópico).
- **Rationale**: escolhida pelo usuário; projeção vira função pura `(data, slot) → sessão`, trivialmente determinística (FR-022) e torna extensão de data fim (FR-006) automática — não há estado de rotação a continuar.
- **Alternatives considered**: (A) fila circular por dia; (C) fila global com horários por dia — descartadas na clarificação.

## R3. `cycleRound` / `cyclePosition` no modelo fixo

- **Decision**: manter as colunas em `scheduled_sessions` (sem migração de sessões). `cycleRound` = nº da semana desde a semana de `startDate` (1-based); `cyclePosition` = ordinal do slot no modelo semanal (ordenado por dia ISO e posição). `slotIndex` = posição do slot dentro do dia.
- **Rationale**: preserva histórico, KPIs e a lógica existente de agrupamento por rodada usada nas estratégias.

## R4. Estratégias de reagendamento com data fim

- **Empurrar fila**: algoritmo atual mantido; `collectNextFreeSlots` passa a parar em `endDate` e retornar o que couber. Sessões excedentes não são criadas; `RescheduleOutcome.unplacedCount` informa a quantidade (edge case "Empurrar fila perto da data fim").
- **Reabsorver no ciclo**: no modelo fixo, slot livre = ocorrência do modelo sem sessão (tópico Dominado/arquivado, ou slot esvaziado por edição/empurrão). Busca o primeiro slot livre após o alvo e ≤ `endDate`; se não houver, comporta-se como **Manter como está** e retorna `noSlotAvailable = true`. O "Caso 2" atual (reprojetar rodadas futuras com rotação) é removido.
- **Manter como está**: inalterado.
- **Rationale**: respeita o princípio III (não quebrar datas-alvo futuras) e reaproveita slots de tópicos já dominados, alinhado ao 80/20.

## R5. Antecipar / estender data fim sem tocar sessões existentes

- **Decision**: no `updateSchedule`, se **apenas** `endDate` mudou: antecipar ⇒ `deletePendingByScheduleIdAfterDate(id, newEnd)`; estender ⇒ projetar só `(oldEnd, newEnd]`. Qualquer outra mudança (slots, início, fuso, exceções) ⇒ reprojeção completa a partir da âncora (comportamento atual).
- **Rationale**: atende FR-005/FR-006 e preserva ajustes manuais de período (`updateSessionPeriod`) quando só o fim muda.

## R6. Migração de cronogramas existentes (US4)

- **Decision**: Flyway `V4__schedule_end_date_and_day_slots.sql` em SQL puro:
  1. `end_date = LEAST(GREATEST(start_date + horizon, MAX(scheduled_date)), start_date + 1 ano)`.
  2. Para cada dia do `available_days_mask` × cada `slot_window`, criar `schedule_day_slots`; tópico = sessão `PENDENTE` mais próxima de `CURRENT_DATE` naquele (dia ISO, `slot_index`) via `DISTINCT ON`; *fallback* = `cycle_slots[k mod n]` na ordem (dia, slot).
  3. Remover sessões `PENDENTE` com `scheduled_date > end_date`; sessões encerradas intocadas.
  4. Dropar `available_days_mask`, `slots_per_day`, `projection_horizon_days`, `schedule_cycle_slots`, `schedule_slot_windows`.
- **Rationale**: reproduz o que o usuário já vê no calendário na semana corrente; SQL puro evita migração Java.
- **Trade-off aceito**: filas antigas maiores que o nº de slots semanais não cabem todas no modelo fixo; o usuário ajusta no novo formulário.

## R7. Exceção "Extra" em dia sem slots

- **Decision**: `schedule_calendar_exceptions.source_day_of_week` (nullable). Obrigatório quando `AVAILABLE` cai em dia da semana sem slots; o dia extra usa os slots do dia de origem. Exceções fora de `[startDate, endDate]` são aceitas e ignoradas (UI sinaliza).

## R8. Front-end: formulário por dia

- **Decision**: `react-hook-form` + `zod` existentes. Estado `weekDays: { dayOfWeek, slots[] }[]` (7 itens fixos); seletor de dia em chips horizontais roláveis (mobile 360 px) com contagem de slots; `useFieldArray` por dia; ação "Copiar para…" (multi-seleção de dias). Seletor de tópico lista Bloco Principal por padrão com toggle "Incluir Baixo Risco" (FR-012).
- **Alternatives considered**: grade semanal tipo agenda — rejeitada para MVP (pior em 360 px).

