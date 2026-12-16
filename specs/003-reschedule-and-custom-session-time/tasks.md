---

description: "Task list for Reagendamento Flexível e Horário Personalizado"
---

# Tasks: Reagendamento Flexível e Horário Personalizado

**Input**: Design documents from `/specs/003-reschedule-and-custom-session-time/`

**Prerequisites**: `plan.md` (required), `research.md`, `data-model.md`, `contracts/api-contracts.md`, `quickstart.md`

**Tests**: JUnit 5 unit and integration tests are included per `plan.md` Technical Context.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each increment.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., `US1`, `US2`, `US3`)
- Include exact file paths in descriptions

---

## Phase 1: Foundational (Domain & Shared Contracts)

**Purpose**: Core domain types, DTOs, and frontend schemas that support all user stories.

- [X] T001 [P] Add `MOVE_NEXT_DAY_CUSTOM_TIME` strategy to `backend/src/main/java/com/cursocron/domain/model/RescheduleStrategy.java`
- [X] T002 [P] Add optional `LocalDate updatedScheduleEndDate` field (`data-model.md` `RescheduleOutcome.updatedScheduleEndDate`) to `backend/src/main/java/com/cursocron/domain/schedule/RescheduleOutcome.java`
- [X] T003 [P] Update TypeScript types for `MOVE_NEXT_DAY_CUSTOM_TIME`, optional `plannedStartAt`/`plannedEndAt` on miss request, and `UpdateSessionTimeRequest` in `frontend/src/lib/api/types.ts`
- [X] T004 [P] Update Zod validation schemas for miss reschedule custom time and session time update (`plannedEndAt > plannedStartAt`) in `frontend/src/lib/validation/executionSchemas.ts`

**Checkpoint**: Shared domain models, API types, and validation schemas are ready.

---

## Phase 2: User Story 1 - Reagendar para o Próximo Dia com Horário Personalizado e Aviso de Conflito (Priority: P1) 🎯 MVP

**Goal**: Permitir que o usuário jogue uma sessão não concluída para o próximo dia no horário escolhido, visualizando de forma discreta os horários já ocupados e eventuais conflitos, sem alterar os outros dias. (Nota: `KEEP_AS_IS` já está funcional e permanece intacto.)

**Independent Test**: Abrir uma sessão pendente, marcar como "Não concluído", selecionar a opção de jogar para o próximo dia, informar um horário conflitante, verificar o aviso discreto não-bloqueante, confirmar e verificar no calendário que a sessão foi adicionada ao próximo dia no horário escolhido.

### Implementation for User Story 1

- [X] T005 [US1] Implement `MOVE_NEXT_DAY_CUSTOM_TIME` allocation in `backend/src/main/java/com/cursocron/domain/schedule/DefaultCyclicScheduleEngine.java` assigning `ScheduledSession.plannedStartAt`, `ScheduledSession.plannedEndAt`, and `ScheduledSession.slotIndex` (`max(slotIndex) + 1` on target day per `data-model.md`)
- [X] T006 [US1] Update miss execution use case to pass optional `plannedStartAt`/`plannedEndAt` and validate required fields when strategy is `MOVE_NEXT_DAY_CUSTOM_TIME` in `backend/src/main/java/com/cursocron/application/usecase/SessionExecutionService.java`
- [X] T007 [US1] Extend `POST /api/v1/sessions/{sessionId}/miss` request DTO and controller mapping per `contracts/api-contracts.md` in `backend/src/main/java/com/cursocron/interfaces/rest/SessionExecutionController.java`
- [X] T008 [US1] Add custom time picker and non-blocking conflict warning (listing occupied slots and subject/topic names) for Option 1 in `frontend/src/components/today/MissedSessionModal.tsx`
- [X] T009 [P] [US1] Add JUnit 5 unit tests for `MOVE_NEXT_DAY_CUSTOM_TIME` (`slotIndex` increment and custom time preservation) in `backend/src/test/java/com/cursocron/domain/schedule/DefaultCyclicScheduleEngineTest.java`

**Checkpoint**: User Story 1 (MVP) is functional and independently testable.

---

## Phase 3: User Story 2 - Empurrar Fila em Cascata Estendendo `endDate` (Priority: P2)

**Goal**: Permitir que a estratégia `PUSH_QUEUE` empurre toda a fila em cascata e estenda automaticamente `CyclicSchedule.endDate` quando não houver slots livres até a data fim original.

**Independent Test**: Em um cronograma com todos os dias até a `endDate` preenchidos, marcar uma sessão como "Não concluído" com `PUSH_QUEUE` e verificar que todas as sessões futuras foram deslocadas e que `CyclicSchedule.endDate` foi estendida automaticamente.

### Implementation for User Story 2

- [X] T010 [US2] Update `applyPushQueue` / `collectNextFreeSlots` in `backend/src/main/java/com/cursocron/domain/schedule/DefaultCyclicScheduleEngine.java` to advance beyond `CyclicSchedule.endDate` (`data-model.md`) until all `itemsToPlace` are allocated and return `updatedScheduleEndDate` in `RescheduleOutcome`
- [X] T011 [US2] Persist updated `CyclicSchedule.endDate` when `RescheduleOutcome.updatedScheduleEndDate` is non-null in `backend/src/main/java/com/cursocron/application/usecase/SessionExecutionService.java`
- [X] T012 [P] [US2] Add JUnit 5 unit tests verifying `PUSH_QUEUE` extends `endDate` when schedule is full in `backend/src/test/java/com/cursocron/domain/schedule/DefaultCyclicScheduleEngineTest.java`

**Checkpoint**: User Stories 1 and 2 both work independently.

---

## Phase 4: User Story 3 - Editar Horário de Sessão Pendente no Calendário (Priority: P3)

**Goal**: Permitir clicar em qualquer sessão com status `PENDENTE` no calendário para personalizar seu horário de início e fim.

**Independent Test**: Clicar em uma sessão `PENDENTE` no calendário, alterar o horário de início/fim, salvar, recarregar a página e confirmar que o novo horário persistiu.

### Implementation for User Story 3

- [X] T013 [US3] Implement `updateSessionTime` use case validating `ScheduledSession` exists, `status == PENDENTE`, and `plannedEndAt > plannedStartAt` (`data-model.md`) in `backend/src/main/java/com/cursocron/application/usecase/SessionExecutionService.java`
- [X] T014 [US3] Add `PATCH /api/v1/sessions/{sessionId}/time` endpoint returning `200 OK` with `ScheduledSessionResponse` per `contracts/api-contracts.md` in `backend/src/main/java/com/cursocron/interfaces/rest/SessionExecutionController.java`
- [X] T015 [US3] Add click-to-edit time modal/popover on `PENDENTE` sessions calling `PATCH /api/v1/sessions/{sessionId}/time` in `frontend/src/app/calendar/page.tsx`
- [X] T016 [P] [US3] Add JUnit 5 test for `PATCH /api/v1/sessions/{sessionId}/time` (valid update, non-pending rejection, invalid time range rejection) in `backend/src/test/java/com/cursocron/interfaces/rest/SessionExecutionControllerTest.java`

**Checkpoint**: All 3 user stories are independently functional.

---

## Phase 5: Polish & Cross-Cutting Concerns

**Purpose**: Final verification across backend, frontend, and end-to-end scenarios.

- [ ] T017 Run backend JUnit 5 test suite (`./mvnw test` or `mvn test`) and fix any regressions
- [ ] T018 [P] Run frontend typecheck/build (`npm run build` or `npm run lint`) in `frontend/`
- [ ] T019 Validate all 4 end-to-end scenarios in `specs/003-reschedule-and-custom-session-time/quickstart.md`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Foundational (Phase 1)**: No dependencies — can start immediately.
- **User Story 1 (Phase 2 - P1)**: Depends on Phase 1 (`T001`–`T004`).
- **User Story 2 (Phase 3 - P2)**: Depends on Phase 1 (`T002`); can run in parallel with US1 after Phase 1, or sequentially after US1 (note shared files `DefaultCyclicScheduleEngine.java` and `SessionExecutionService.java`).
- **User Story 3 (Phase 4 - P3)**: Depends on Phase 1 (`T003`, `T004`); can run in parallel with US1/US2.
- **Polish (Phase 5)**: Depends on all desired user stories being complete.

### Parallel Opportunities

- All Phase 1 tasks (`T001`–`T004`) can run in parallel.
- Within each story, unit/integration test tasks marked `[P]` can be written in parallel with frontend tasks.

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Foundational (`T001`–`T004`)
2. Complete Phase 2: User Story 1 (`T005`–`T009`)
3. **STOP and VALIDATE**: Test Option 1 custom time + conflict warning independently.

### Incremental Delivery

1. Phase 1 → Foundation ready
2. Phase 2 (US1) → MVP ready
3. Phase 3 (US2) → Cascade `endDate` extension ready
4. Phase 4 (US3) → Calendar session time editing ready
5. Phase 5 → Full verification
