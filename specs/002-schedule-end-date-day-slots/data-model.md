# Data Model: Data Fim do Cronograma e Slots por Dia da Semana

## CyclicSchedule (domínio) / `cyclic_schedules`

| Campo | Tipo | Regra |
|-------|------|-------|
| id, planId, name, status, startDate, timezone, createdAt, updatedAt | — | inalterados |
| **endDate** | `LocalDate` / `DATE NOT NULL` | `startDate ≤ endDate ≤ startDate + 1 ano` (domínio); DB: `CHECK (end_date >= start_date)` |
| **daySlots** | `List<DaySlot>` | ≤ 12 por dia; sem sobreposição no mesmo dia; status `ATIVO` exige ≥ 1 slot com tópico elegível |
| calendarExceptions | `List<ScheduleCalendarException>` | + `sourceDayOfWeek` |
| ~~availableDaysMask, slotsPerDay, projectionHorizonDays, cycleSlots, slotWindows~~ | — | **removidos** |

Métodos de domínio:
- `slotsFor(LocalDate date)`: `[]` se fora de `[startDate, endDate]` ou exceção `BLOCKED`; slots de `sourceDayOfWeek` (ou do próprio dia) se `AVAILABLE`; senão slots do dia da semana.
- `isActiveOn(LocalDate)`: `!slotsFor(date).isEmpty()`.

## DaySlot (novo) / `schedule_day_slots`

| Campo | Coluna | Regra |
|-------|--------|-------|
| id | `id UUID PK` | |
| — | `schedule_id UUID FK → cyclic_schedules ON DELETE CASCADE` | |
| dayOfWeek | `day_of_week SMALLINT CHECK 1..7` (ISO) | |
| position | `position INT ≥ 0` | `UNIQUE (schedule_id, day_of_week, position)`; ordem = índice no array |
| startTime / endTime | `TIME NOT NULL` | `end > start` salvo se `crossesMidnight`; `end ≠ start` |
| crossesMidnight | `BOOLEAN DEFAULT FALSE` | |
| topicId | `topic_id UUID FK → study_topics ON DELETE RESTRICT` | tópico do mesmo plano |

Sobreposição (mesmo dia): intervalos `[start, end')`, onde `end' = end + 24h` se cruza meia-noite; dois slots sobrepostos ⇒ `DomainValidationException("daySlots[d][i]")`.

## ScheduleCalendarException / `schedule_calendar_exceptions`

- **+ `sourceDayOfWeek`** (`source_day_of_week SMALLINT NULL CHECK 1..7`): obrigatório quando `AVAILABLE` em dia da semana sem slots; deve apontar para dia com slots.

## ScheduledSession / `scheduled_sessions` (sem alteração de schema)

- `slotIndex` = `DaySlot.position`; `cycleRound` = semana desde a semana de `startDate` (1-based); `cyclePosition` = ordinal do slot no modelo semanal.
- Invariante nova: nenhuma sessão `PENDENTE` com `scheduledDate > schedule.endDate`.
- Estados `PENDENTE → CONCLUIDO | NAO_CONCLUIDO` inalterados; encerradas imutáveis.

## Transições na edição

```mermaid
flowchart TD
  U[updateSchedule] --> Q{Só endDate mudou?}
  Q -- antecipou --> D["delete PENDENTE > newEnd"]
  Q -- estendeu --> P["projetar (oldEnd, newEnd]"]
  Q -- não --> R["delete PENDENTE ≥ âncora; projetar [âncora, endDate]"]
```

## Migração `V4__schedule_end_date_and_day_slots.sql`

Ver [research.md R6](./research.md#r6-migração-de-cronogramas-existentes-us4).

