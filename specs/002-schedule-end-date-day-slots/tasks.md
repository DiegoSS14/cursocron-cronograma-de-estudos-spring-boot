---

description: "Actionable, dependency-ordered task list for Data Fim do Cronograma e Slots por Dia da Semana"
---

# Tasks: Data Fim do Cronograma e Slots por Dia da Semana

**Input**: Design documents from `/specs/002-schedule-end-date-day-slots/`

**Prerequisites**: `plan.md` (required), `spec.md` (required for user stories), `research.md`, `data-model.md`, `contracts/schedules-api.md`, `quickstart.md`

**Tests**: Automated domain, contract/schema, and Testcontainers integration tests are included as required by the CursoCron Constitution quality gates (`Testes Determinísticos de Domínio`) and `plan.md` / `quickstart.md`.

**Organization**: Tasks are grouped by user story (`US1`..`US4`) to enable independent implementation, verification, and incremental delivery after completing the shared schema/aggregate foundation.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks in the same phase)
- **[Story]**: Which user story this task belongs to (`[US1]`, `[US2]`, `[US3]`, `[US4]`)
- Exact repository-relative file paths are included in every task description
- Field constraints reference their canonical definitions in `data-model.md` (`Entity.field`)

## Path Conventions

- **Backend**: `backend/src/main/java/com/cursocron/`, `backend/src/main/resources/`, `backend/src/test/java/com/cursocron/`
- **Frontend**: `frontend/src/`
- **Specs / Contracts**: `specs/001-pareto-study-mvp/contracts/`, `specs/002-schedule-end-date-day-slots/`

---

## Phase 1: Setup (Shared Contracts & API Types)

**Purpose**: Align the OpenAPI specification and shared REST DTOs / TypeScript contracts with the delta defined in `contracts/schedules-api.md` before refactoring persistence, domain logic, and UI.

- [X] T001 [P] Update `/schedules` and `/sessions/{id}/miss` schemas (`endDate`, `weekDays`, `sourceDayOfWeek`, `weeklySlotsCount`, `warnings`, `unplacedCount`, `noSlotAvailable`) in `specs/001-pareto-study-mvp/contracts/openapi.yaml`
- [X] T002 [P] Update schedule request/detail/summary and missed-session TypeScript interfaces (`CreateScheduleRequest`, `UpdateScheduleRequest`, `CyclicScheduleResponse`, `CyclicScheduleDetailResponse`, `CalendarExceptionDto`, `MissSessionResultResponse`) in `frontend/src/lib/api/types.ts` and `frontend/src/lib/api/schedules.ts`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Core Flyway schema migration, domain aggregate replacement (`CyclicSchedule`, `DaySlot`, `ScheduleCalendarException`), JPA persistence mapping, and REST DTO records that MUST be complete before user story behaviors and UI flows are finalized.

**⚠️ CRITICAL**: Because `ddl-auto=validate` and the `CyclicSchedule` Java record constructor enforce schema/aggregate parity across `backend/`, complete Phase 2 before starting Phases 3–6.

- [X] T003 Author Flyway migration `backend/src/main/resources/db/migration/V4__schedule_end_date_and_day_slots.sql` creating `schedule_day_slots` (enforcing `DaySlot.id` per `data-model.md`, `DaySlot.dayOfWeek` per `data-model.md`, `DaySlot.position` per `data-model.md`, `DaySlot.startTime` per `data-model.md`, `DaySlot.endTime` per `data-model.md`, `DaySlot.crossesMidnight` per `data-model.md`, and `DaySlot.topicId` per `data-model.md`), adding `cyclic_schedules.end_date` (`CyclicSchedule.endDate` DB constraint per `data-model.md`) and `schedule_calendar_exceptions.source_day_of_week` (`ScheduleCalendarException.sourceDayOfWeek` DB constraint per `data-model.md`), migrating existing rows and cleaning `PENDENTE` sessions after `end_date` (`ScheduledSession.scheduledDate` invariant per `data-model.md`), and dropping legacy columns/tables (`available_days_mask`, `slots_per_day`, `projection_horizon_days`, `schedule_cycle_slots`, `schedule_slot_windows`)
- [X] T004 [P] Create `DaySlot` domain record in `backend/src/main/java/com/cursocron/domain/model/DaySlot.java` enforcing `DaySlot.id` per `data-model.md`, `DaySlot.dayOfWeek` per `data-model.md`, `DaySlot.position` per `data-model.md`, `DaySlot.startTime` per `data-model.md`, `DaySlot.endTime` per `data-model.md`, `DaySlot.crossesMidnight` per `data-model.md`, and `DaySlot.topicId` per `data-model.md`, and delete `backend/src/main/java/com/cursocron/domain/model/ScheduleSlotWindow.java`
- [X] T005 [P] Add `sourceDayOfWeek` to `backend/src/main/java/com/cursocron/domain/model/ScheduleCalendarException.java` enforcing `ScheduleCalendarException.sourceDayOfWeek` per `data-model.md`
- [X] T006 Refactor `CyclicSchedule` aggregate in `backend/src/main/java/com/cursocron/domain/model/CyclicSchedule.java` replacing `availableDaysMask`, `slotsPerDay`, `projectionHorizonDays`, `cycleSlots`, and `slotWindows` with `CyclicSchedule.endDate` per `data-model.md`, `CyclicSchedule.daySlots` per `data-model.md` (including same-day overlap detection across midnight), and `CyclicSchedule.calendarExceptions` per `data-model.md` (validating `ScheduleCalendarException.sourceDayOfWeek` per `data-model.md` against configured days), and add `slotsFor(LocalDate)` and `isActiveOn(LocalDate)`
- [X] T007 [P] Create `ScheduleDaySlotJpaEntity` in `backend/src/main/java/com/cursocron/infrastructure/persistence/entity/ScheduleDaySlotJpaEntity.java` and `ScheduleDaySlotSpringDataRepository` in `backend/src/main/java/com/cursocron/infrastructure/persistence/repository/ScheduleDaySlotSpringDataRepository.java`, and remove `ScheduleCycleSlotJpaEntity`, `ScheduleSlotWindowJpaEntity`, `ScheduleCycleSlotSpringDataRepository`, and `ScheduleSlotWindowSpringDataRepository` under `backend/src/main/java/com/cursocron/infrastructure/persistence/`
- [X] T008 Update `CyclicScheduleJpaEntity` and `ScheduleCalendarExceptionJpaEntity` in `backend/src/main/java/com/cursocron/infrastructure/persistence/entity/`, `CyclicSchedulePersistenceMapper` in `backend/src/main/java/com/cursocron/infrastructure/persistence/mapper/CyclicSchedulePersistenceMapper.java`, and `CyclicScheduleRepositoryAdapter` in `backend/src/main/java/com/cursocron/infrastructure/persistence/adapter/CyclicScheduleRepositoryAdapter.java` to persist `endDate`, `daySlots`, and `sourceDayOfWeek`
- [X] T009 [P] Add `deletePendingByScheduleIdAfterDate(UUID scheduleId, LocalDate maxDateInclusive)` to `backend/src/main/java/com/cursocron/application/port/ScheduledSessionRepositoryPort.java`, `backend/src/main/java/com/cursocron/infrastructure/persistence/repository/ScheduledSessionSpringDataRepository.java`, and `backend/src/main/java/com/cursocron/infrastructure/persistence/adapter/ScheduledSessionRepositoryAdapter.java` (preserving terminal sessions per `ScheduledSession.status` in `data-model.md`)
- [X] T010 [P] Create `WeekDaySlotsDto` and `DaySlotDto` (and `DaySlotResponseDto`), remove `SlotWindowDto`, and update `CreateScheduleRequest`, `UpdateScheduleRequest`, `CalendarExceptionDto`, `CyclicScheduleResponse`, `CyclicScheduleDetailResponse`, and `MissSessionResultResponse` in `backend/src/main/java/com/cursocron/interfaces/rest/dto/` per `contracts/schedules-api.md`
- [X] T011 Update existing schedule test fixtures in `backend/src/test/java/com/cursocron/domain/model/DomainModelInvariantsTest.java`, `backend/src/test/java/com/cursocron/contract/PlanOriginDecouplingContractTest.java`, `backend/src/test/java/com/cursocron/integration/MultipleSchedulesAndRescheduleIntegrationTest.java`, and `backend/src/test/java/com/cursocron/integration/TodayDashboardAndKpisIntegrationTest.java` to compile with the new `CyclicSchedule` and `DaySlot` constructors

**Checkpoint**: Foundation ready — database schema, domain aggregate, persistence adapters, and REST DTOs match `data-model.md` and `contracts/schedules-api.md`.

---

## Phase 3: User Story 1 - Cronograma respeita a data fim (Priority: P1) 🎯 MVP

**Goal**: Eliminate infinite lazy projection by enforcing an inclusive `endDate` (`startDate ≤ endDate ≤ startDate + 1 year`), projecting deterministically over `[anchorDate, endDate]` on save, supporting non-destructive shortening/extending of `endDate`, clamping all 3 missed-session reschedule strategies at `endDate` (reporting `unplacedCount` / `noSlotAvailable`), and surfacing `endDate` (+28-day default) and period range `início – fim` in the UI.

**Independent Test**: Create a schedule from `2026-12-15` to `2026-12-31`, navigate the calendar to January/February 2027 (and up to 12 months ahead), and verify zero sessions appear after `2026-12-31`; shorten `endDate` to `2026-12-24` and verify only `PENDENTE` sessions on `25..31/12` are deleted while closed sessions remain intact; extend `endDate` to `2027-01-31` and verify January sessions are projected without altering December sessions.

### Tests for User Story 1

- [X] T012 [P] [US1] Add domain validation unit tests for `CyclicSchedule.endDate` (`endDate < startDate`, `endDate == startDate`, `endDate > startDate + 1 year`) in `backend/src/test/java/com/cursocron/domain/model/CyclicScheduleValidationTest.java`
- [X] T013 [P] [US1] Update `backend/src/test/java/com/cursocron/domain/schedule/PushQueueStrategyTest.java` and `backend/src/test/java/com/cursocron/domain/schedule/ReabsorbCircularStrategyTest.java` to verify clamping at `endDate`, `unplacedCount` when pushed items overflow `endDate`, and `noSlotAvailable` when no free slot exists up to `endDate`
- [X] T014 [P] [US1] Create `backend/src/test/java/com/cursocron/integration/ScheduleEndDateIntegrationTest.java` verifying read-only `GET /sessions` 12 months ahead with zero sessions after `endDate` (SC-001), shortening/extending `endDate` while preserving closed sessions (SC-002), past `endDate` warning (`END_DATE_IN_PAST`), and pause/reactivate after `endDate`

### Implementation for User Story 1

- [X] T015 [P] [US1] Add `unplacedCount` and `noSlotAvailable` to `backend/src/main/java/com/cursocron/domain/schedule/RescheduleOutcome.java` and clamp `AvailableSlotTimeline` iteration at `schedule.endDate()` (including midnight-crossing slots starting on `endDate`) in `backend/src/main/java/com/cursocron/domain/schedule/AvailableSlotTimeline.java`
- [X] T016 [US1] Update `backend/src/main/java/com/cursocron/domain/schedule/DefaultCyclicScheduleEngine.java` so `projectFutureSessions` never emits sessions with `ScheduledSession.scheduledDate` after `CyclicSchedule.endDate` per `data-model.md`, `PUSH_QUEUE` stops at `endDate` populating `unplacedCount`, and `REABSORB_CIRCULAR` searches only free model slots `≤ endDate` (falling back to `noSlotAvailable = true` without altering future rounds)
- [X] T017 [US1] Refactor `backend/src/main/java/com/cursocron/application/usecase/CyclicScheduleManagementService.java` to remove `extendActiveSchedulesUpTo`, make `listSessions` `@Transactional(readOnly = true)`, project `[anchorDate, endDate]` on `createSchedule`/reactivation, apply the `endDate`-only diff transition on `updateSchedule` (`deletePendingByScheduleIdAfterDate` when shortened; project `(oldEnd, newEnd]` when extended; full reproject from anchor otherwise), and emit `END_DATE_IN_PAST` in warnings when `endDate < referenceDate`
- [X] T018 [P] [US1] Remove the `extendActiveSchedulesUpTo` call and `LOOKAHEAD_EXTENSION_DAYS` from `backend/src/main/java/com/cursocron/application/usecase/TodayDashboardService.java` and make `getTodayDashboard` `@Transactional(readOnly = true)`
- [X] T019 [US1] Propagate `unplacedCount` and `noSlotAvailable` in `backend/src/main/java/com/cursocron/application/usecase/SessionExecutionService.java` and update `backend/src/main/java/com/cursocron/interfaces/rest/ScheduleController.java` and `backend/src/main/java/com/cursocron/interfaces/rest/SessionController.java` to map `endDate`, `warnings`, `unplacedCount`, and `noSlotAvailable`
- [X] T020 [P] [US1] Add `endDate` schema validation (required ISO date, enforcing `CyclicSchedule.endDate` bounds `startDate ≤ endDate ≤ startDate + 1 year` per `data-model.md`) in `frontend/src/lib/validation/scheduleSchemas.ts`
- [X] T021 [US1] Replace the `projectionHorizonDays` input with an inclusive `endDate` field (defaulting to `startDate + 28 days` on new schedules), display `início – fim` on schedule summary cards, and show `END_DATE_IN_PAST` / out-of-range exception notices in `frontend/src/components/calendar/ScheduleManagerPanel.tsx`
- [X] T022 [P] [US1] Display schedule period `início – fim` and surface `unplacedCount` / `noSlotAvailable` feedback banners after missed-session rescheduling in `frontend/src/components/calendar/CalendarAgendaView.tsx`, `frontend/src/app/page.tsx`, and `frontend/src/components/today/MissedSessionModal.tsx`

**Checkpoint**: User Story 1 is complete — schedules strictly respect `endDate`, `GET /sessions` and `GET /today` have zero projection side effects, and rescheduling strategies clamp cleanly at `endDate`.

---

## Phase 4: User Story 2 - Slots com horário e conteúdo integrados (Priority: P2)

**Goal**: Unify time window and study topic into a single editable slot item (`startTime`, `endTime`, `crossesMidnight`, `topicId`) with inline time/overlap validation, Pareto 80/20 Principal Block default topic filtering (with optional Low Risk toggle), and per-slot reorder, duplicate, and remove actions.

**Independent Test**: Open the schedule form, add two slots on a day (`19:00–20:00` Topic A; `20:15–21:00` Topic B), verify invalid end times and overlapping intervals block submission pointing to the offending slot, save, and confirm both sessions appear on the calendar with their exact times and topics.

### Tests for User Story 2

- [X] T023 [P] [US2] Add domain unit tests for integrated `DaySlot` time bounds (`DaySlot.startTime`, `DaySlot.endTime`, `DaySlot.crossesMidnight`), same-day slot overlap detection, and topic plan-membership/eligibility rules (`DaySlot.topicId`, `CyclicSchedule.daySlots`) in `backend/src/test/java/com/cursocron/domain/model/CyclicScheduleValidationTest.java`
- [X] T024 [P] [US2] Create `frontend/src/tests/scheduleSchemas.test.ts` testing integrated slot validation (`endTime > startTime` unless `crossesMidnight`, `endTime !== startTime`, and same-day overlap errors)

### Implementation for User Story 2

- [X] T025 [US2] Implement integrated `DaySlot` construction, plan-ownership check (`DaySlot.topicId` per `data-model.md`), active-schedule eligibility validation (`CyclicSchedule.daySlots` per `data-model.md`), and `reprojectActiveSchedulesForTopic` lookup over `schedule.daySlots()` in `backend/src/main/java/com/cursocron/application/usecase/CyclicScheduleManagementService.java`
- [X] T026 [P] [US2] Replace `slotWindowSchema` and `cycleTopicIds` with integrated `daySlotSchema` (enforcing `DaySlot.startTime` per `data-model.md`, `DaySlot.endTime` per `data-model.md`, `DaySlot.crossesMidnight` per `data-model.md`, `DaySlot.topicId` per `data-model.md`, and same-day overlap checks on `CyclicSchedule.daySlots` per `data-model.md`) in `frontend/src/lib/validation/scheduleSchemas.ts`
- [X] T027 [US2] Build the integrated slot editor row (`startTime`, `endTime`, `crossesMidnight`, Pareto 80/20 topic selector defaulting to `PRINCIPAL` with an optional "Incluir Baixo Risco" toggle, plus reorder up/down, duplicate, and remove controls) removing the separate time-window and global topic-queue sections in `frontend/src/components/calendar/ScheduleManagerPanel.tsx`

**Checkpoint**: User Stories 1 AND 2 work — each slot binds time window + Pareto topic in one place with full client/server validation.

---

## Phase 5: User Story 3 - Cada dia da semana com sua própria fila (Priority: P2)

**Goal**: Allow independent slot lists for each day of the week (Monday–Sunday) operating as a fixed weekly template (`(date, daySlot) → session`), treat days with zero slots as unavailable (eliminating global `availableDaysOfWeek` and `slotsPerDay`), support one-action "Copiar para outros dias", and support `sourceDayOfWeek` for `AVAILABLE` calendar exceptions on days without slots.

**Independent Test**: Configure Monday with 1 slot (`19:00–20:30`) and Saturday with 3 slots (`08:00–09:30`, `10:00–11:30`, `14:00–15:30`), leaving other days empty; verify the calendar projects 1 session on Mondays, 3 on Saturdays, and 0 on other days, and verify copying Monday's queue to Tuesday/Wednesday populates both days in one action.

### Tests for User Story 3

- [X] T028 [P] [US3] Update `backend/src/test/java/com/cursocron/domain/schedule/CyclicScheduleEngineTest.java` to test fixed weekly per-day slot projection, empty days treated as unavailable, ineligible topic skipping without shifting sibling slots, `AVAILABLE` exceptions using `sourceDayOfWeek`, `cycleRound` / `cyclePosition` derivation, and 100% deterministic projection
- [X] T029 [P] [US3] Extend `frontend/src/tests/scheduleSchemas.test.ts` with tests for 7-day `weekDays` structure (`≤ 12` slots/day, at least 1 slot across the week, and mandatory `sourceDayOfWeek` pointing to a populated day when an `AVAILABLE` exception falls on an empty weekday)

### Implementation for User Story 3

- [X] T030 [US3] Implement fixed weekly per-day slot resolution (`schedule.slotsFor(date)` including `AVAILABLE` exception `sourceDayOfWeek` fallback) and `ScheduledSession` metadata calculation (`ScheduledSession.slotIndex`, `ScheduledSession.cycleRound`, and `ScheduledSession.cyclePosition` per `data-model.md`) in `backend/src/main/java/com/cursocron/domain/schedule/AvailableSlotTimeline.java` and `backend/src/main/java/com/cursocron/domain/schedule/DefaultCyclicScheduleEngine.java`
- [X] T031 [US3] Map `weekDays` (`MONDAY`..`SUNDAY`), `weeklySlotsCount`, and `calendarExceptions[].sourceDayOfWeek` in `backend/src/main/java/com/cursocron/application/usecase/CyclicScheduleManagementService.java` and `backend/src/main/java/com/cursocron/interfaces/rest/ScheduleController.java` (enforcing unique `dayOfWeek`, `CyclicSchedule.daySlots` max 12 per day and ≥ 1 total active slot per `data-model.md`, and `ScheduleCalendarException.sourceDayOfWeek` per `data-model.md`)
- [X] T032 [P] [US3] Add `weekDays` array validation (`DaySlot.dayOfWeek` per `data-model.md`, `CyclicSchedule.daySlots` per-day cap and ≥ 1 total slot per `data-model.md`) and `calendarExceptionSchema` `sourceDayOfWeek` cross-day refinement (`ScheduleCalendarException.sourceDayOfWeek` per `data-model.md`) in `frontend/src/lib/validation/scheduleSchemas.ts`
- [X] T033 [US3] Implement scrollable mobile-first weekday chips (`Seg`–`Dom` with slot count badges), per-day `useFieldArray` slot list, multi-day "Copiar fila para…" action, and conditional `sourceDayOfWeek` selector on `AVAILABLE` calendar exceptions (removing global `availableDaysOfWeek` and `slotsPerDay` controls) in `frontend/src/components/calendar/ScheduleManagerPanel.tsx`

**Checkpoint**: User Stories 1, 2, AND 3 are complete — each weekday manages its own integrated slot queue with copy-day convenience and mobile-first ergonomics.

---

## Phase 6: User Story 4 - Migração transparente de cronogramas existentes (Priority: P3)

**Goal**: Guarantee that schedules created under the `001` schema (`available_days_mask`, `slots_per_day`, `projection_horizon_days`, `schedule_slot_windows`, `schedule_cycle_slots`) convert seamlessly to `end_date` + `schedule_day_slots` without altering any closed (`CONCLUIDO` / `NAO_CONCLUIDO`) sessions or `study_execution_logs`, and load cleanly in the redesigned edit form.

**Independent Test**: Seed a PostgreSQL database at Flyway `V3` with legacy schedules (including pending sessions beyond `end_date` and closed historical sessions), apply `V4__schedule_end_date_and_day_slots.sql`, verify 100% of closed sessions and execution logs remain byte-identical, pending sessions beyond `end_date` are removed, and `GET /schedules/{id}` + `ScheduleManagerPanel` edit mode load the converted weekday slots and `endDate`.

### Tests for User Story 4

- [X] T034 [P] [US4] Create `backend/src/test/java/com/cursocron/integration/V4MigrationIntegrationTest.java` using Testcontainers + Flyway (migrating `V1..V3`, inserting legacy schedules/windows/cycleSlots/sessions, then running `V4`) to verify `end_date` clamping (`≤ start_date + 1 year`), `DISTINCT ON` nearest-`PENDENTE` topic assignment with `cycle_slots[k mod n]` fallback, deletion of `PENDENTE > end_date`, and 100% immutability of `CONCLUIDO` / `NAO_CONCLUIDO` sessions and `study_execution_logs` (SC-005)

### Implementation for User Story 4

- [X] T035 [US4] Refine edge-case SQL handling in `backend/src/main/resources/db/migration/V4__schedule_end_date_and_day_slots.sql` for paused/archived schedules without pending sessions (`cycle_slots[k mod n]` fallback) and schedules whose `MAX(scheduled_date)` exceeds `start_date + INTERVAL '1 year'`
- [X] T036 [US4] Ensure edit-mode hydration in `frontend/src/components/calendar/ScheduleManagerPanel.tsx` normalizes sparse `weekDays` responses from migrated schedules into all 7 weekday tabs (`MONDAY`..`SUNDAY`), preserving topics that became `DOMINADO` or archived with visual ineligibility badges

**Checkpoint**: All 4 user stories are functional and verified — legacy data migrates cleanly and opens in the new weekday editor.

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: Final responsive UX verification (360 px mobile-first constraint), frontend component tests, and end-to-end validation per `quickstart.md`.

- [X] T037 [P] Add component tests for `ScheduleManagerPanel` (default `+28d` `endDate`, weekday chip switching, integrated slot creation, "Copiar para outros dias", and 360 px layout classes) in `frontend/src/tests/ScheduleManagerPanel.test.tsx` and update `frontend/src/tests/MissedSessionModal.test.tsx` for `unplacedCount` / `noSlotAvailable` notices
- [X] T038 Audit and refine 360 px mobile responsiveness (no horizontal overflow on weekday chips, slot time inputs, topic selector, and copy-day popover per SC-006) in `frontend/src/components/calendar/ScheduleManagerPanel.tsx` and `frontend/src/components/calendar/CalendarAgendaView.tsx`
- [X] T039 Execute full backend and frontend verification suites (`mvn test` in `backend/`, `npm run typecheck` and `npm test` in `frontend/`) and validate all scenarios in `specs/002-schedule-end-date-day-slots/quickstart.md`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1: Setup (`T001`–`T002`)**: No dependencies — can start immediately in parallel.
- **Phase 2: Foundational (`T003`–`T011`)**: Depends on Phase 1 — **BLOCKS** all user stories because Flyway `V4` and the `CyclicSchedule` / `DaySlot` aggregate replace the `001` columns and constructor signature.
- **Phase 3: User Story 1 (`T012`–`T022`, P1 🎯 MVP)**: Depends on Phase 2 — delivers the bug fix (`endDate` hard bound, removal of lazy projection, strategy clamping).
- **Phase 4: User Story 2 (`T023`–`T027`, P2)**: Depends on Phase 2 (and integrates cleanly into `ScheduleManagerPanel.tsx` after or alongside US1).
- **Phase 5: User Story 3 (`T028`–`T033`, P2)**: Depends on Phase 2 and builds on the integrated slot row from US2 (`T026`–`T027`) for per-weekday queues and copy-day UX.
- **Phase 6: User Story 4 (`T034`–`T036`, P3)**: Depends on Phase 2 (`T003` migration) and Phase 5 (`T033` edit-mode weekday hydration).
- **Phase 7: Polish (`T037`–`T039`)**: Depends on Phases 3–6 completion.

### User Story Dependency Graph

```text
Phase 1 (Setup)
   └──► Phase 2 (Foundational: V4 SQL + CyclicSchedule/DaySlot + JPA + DTOs)
           ├──► Phase 3: US1 (P1 - Data Fim & Fim da Projeção Infinita) 🎯 MVP
           ├──► Phase 4: US2 (P2 - Slot Integrado: Horário + Tópico 80/20)
           │       └──► Phase 5: US3 (P2 - Fila Própria por Dia da Semana + Copiar Dia)
           │               └──► Phase 6: US4 (P3 - Migração Transparente V3 → V4)
           └──► Phase 7: Polish & Quickstart Validation (360 px + Full Test Suites)
```

### Within Each User Story

- Unit/integration test specifications (`[P]`) are authored first to lock expected invariants.
- Domain engine / timeline rules before application use cases (`CyclicScheduleManagementService`, `SessionExecutionService`, `TodayDashboardService`).
- Application use cases and REST controllers before or in parallel with Zod schemas (`scheduleSchemas.ts`) and React UI (`ScheduleManagerPanel.tsx`).

### Parallel Opportunities

- **Setup**: `T001` (OpenAPI) and `T002` (TypeScript API types) run in parallel.
- **Foundational**: `T004` (`DaySlot`), `T005` (`ScheduleCalendarException`), `T007` (JPA day-slot entity/repo), `T009` (`deletePendingByScheduleIdAfterDate`), and `T010` (REST DTOs) touch independent files and can run in parallel once `T003` is drafted.
- **US1**: `T012`, `T013`, `T014` (backend tests) + `T015` (`RescheduleOutcome` / `AvailableSlotTimeline`) + `T018` (`TodayDashboardService`) + `T020` (`scheduleSchemas.ts`) can run in parallel across backend and frontend.
- **US2**: `T023` (Java validation tests), `T024` (Vitest schema tests), `T025` (backend service validation), and `T026` (Zod slot schema) can run in parallel before `T027` (`ScheduleManagerPanel.tsx`).
- **US3**: `T028` (Java engine tests), `T029` (Vitest weekday tests), and `T032` (Zod weekday/exception schema) can run in parallel with `T030`–`T031` (backend engine/controller).
- **US4**: `T034` (`V4MigrationIntegrationTest`) and `T036` (frontend edit hydration) can run in parallel.

---

## Parallel Examples

### Parallel Example: User Story 1 (MVP)

```bash
# Backend tests & frontend schema validation in parallel:
Task T012: "Add domain validation unit tests for CyclicSchedule.endDate in backend/src/test/java/com/cursocron/domain/model/CyclicScheduleValidationTest.java"
Task T013: "Update PushQueueStrategyTest.java and ReabsorbCircularStrategyTest.java in backend/src/test/java/com/cursocron/domain/schedule/"
Task T014: "Create ScheduleEndDateIntegrationTest.java in backend/src/test/java/com/cursocron/integration/ScheduleEndDateIntegrationTest.java"
Task T020: "Add endDate schema validation in frontend/src/lib/validation/scheduleSchemas.ts"
```

### Parallel Example: User Story 2

```bash
# Backend slot eligibility + frontend Zod slot schema in parallel:
Task T023: "Add domain unit tests for integrated DaySlot time bounds and overlaps in backend/src/test/java/com/cursocron/domain/model/CyclicScheduleValidationTest.java"
Task T024: "Create scheduleSchemas.test.ts in frontend/src/tests/scheduleSchemas.test.ts"
Task T025: "Implement integrated DaySlot construction and eligibility checks in backend/src/main/java/com/cursocron/application/usecase/CyclicScheduleManagementService.java"
Task T026: "Replace slotWindowSchema and cycleTopicIds with integrated daySlotSchema in frontend/src/lib/validation/scheduleSchemas.ts"
```

### Parallel Example: User Story 3

```bash
# Backend fixed-weekly projection tests + frontend weekday Zod refinements in parallel:
Task T028: "Update CyclicScheduleEngineTest.java in backend/src/test/java/com/cursocron/domain/schedule/CyclicScheduleEngineTest.java"
Task T029: "Extend scheduleSchemas.test.ts in frontend/src/tests/scheduleSchemas.test.ts"
Task T032: "Add weekDays array validation and sourceDayOfWeek refinement in frontend/src/lib/validation/scheduleSchemas.ts"
```

### Parallel Example: User Story 4

```bash
# Backend V4 Testcontainers migration test + frontend sparse weekday hydration in parallel:
Task T034: "Create V4MigrationIntegrationTest.java in backend/src/test/java/com/cursocron/integration/V4MigrationIntegrationTest.java"
Task T036: "Ensure edit-mode hydration normalizes sparse weekDays in frontend/src/components/calendar/ScheduleManagerPanel.tsx"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete **Phase 1: Setup** (`T001`–`T002`).
2. Complete **Phase 2: Foundational** (`T003`–`T011`) to establish the `V4` schema and `CyclicSchedule` aggregate.
3. Complete **Phase 3: User Story 1** (`T012`–`T022`).
4. **STOP and VALIDATE**: Run `ScheduleEndDateIntegrationTest` and verify in the calendar UI that navigating 12 months ahead never creates or displays sessions past `endDate`, and shortening/extending `endDate` preserves 100% of closed sessions.

### Incremental Delivery

1. **Setup + Foundational** → Schema `V4`, domain records, JPA adapters, and DTO contracts ready.
2. **Add US1 (P1)** → Bug fixed (`endDate` hard bound, read-only `GET /sessions` & `GET /today`, clamped rescheduling).
3. **Add US2 (P2)** → Integrated slot editor (time + `crossesMidnight` + Pareto 80/20 topic in a single row).
4. **Add US3 (P2)** → Independent Monday–Sunday slot queues, fixed weekly projection, "Copiar para outros dias", and `sourceDayOfWeek` on extra days.
5. **Add US4 (P3)** → Verified `V3 → V4` migration of legacy schedules with zero historical loss.
6. **Polish** → 360 px mobile audit + full backend/frontend test suites (`quickstart.md`).

