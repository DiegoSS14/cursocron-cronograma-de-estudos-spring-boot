---

description: "Lista de tarefas acionáveis e ordenadas por dependência para o MVP de Planejamento e Acompanhamento de Estudos Pareto 80/20 (CursoCron)"
---

# Tasks: MVP de Planejamento e Acompanhamento de Estudos Pareto 80/20 (CursoCron)

**Input**: Documentos de design em `specs/001-pareto-study-mvp/` (`plan.md`, `spec.md`, `data-model.md`, `research.md`, `quickstart.md`, `contracts/openapi.yaml`, `contracts/domain-ports.md` e protótipos visuais em `design/stitch_pareto_study_planner_pwa/`)

**Prerequisites**: [plan.md](./plan.md), [spec.md](./spec.md), [data-model.md](./data-model.md), [contracts/openapi.yaml](./contracts/openapi.yaml), [contracts/domain-ports.md](./contracts/domain-ports.md), [quickstart.md](./quickstart.md) e [pareto_80_20_study_design_system.md](./design/stitch_pareto_study_planner_pwa/pareto_80_20_study_design_system.md)

**Tests**: Incluídos explicitamente conforme os Portões de Qualidade da Constituição e a solicitação do usuário — cobertura unitária determinística para motor cíclico, 3 estratégias de reagendamento e KPIs, teste de contrato de desacoplamento (`PlanOrigin.AI_GENERATED` / `SC-006`), testes de integração com Testcontainers PostgreSQL 16 (incluindo trigger de imutabilidade) e testes de componentes críticos de interface com Vitest + React Testing Library.

**Organization**: Tarefas agrupadas por fase de infraestrutura/fundação e por User Story (`US1` a `US6` em ordem de prioridade P1 → P2 → P3), com pré-requisitos, arquivos/módulos afetados e critérios objetivos de validação em cada item.

## Format: `[ID] [P?] [Story?] Description`

- **[P]**: Pode rodar em paralelo (arquivos distintos, sem dependência de tarefas incompletas da mesma onda)
- **[Story]**: User Story atendida (`US1`..`US6`), obrigatório nas fases de história e omitido em Setup, Foundational e Polish
- Caminhos exatos de arquivos relativos à raiz do repositório (`backend/`, `frontend/`, raiz)

## Referências de Design (Protótipos & Design System)

Todas as tarefas de interface nas fases `Foundational` e `US1`–`US6` devem seguir a hierarquia visual definida em `specs/001-pareto-study-mvp/design/stitch_pareto_study_planner_pwa/`:
- **Design System**: `pareto_80_20_study_design_system.md` (paleta dual-mode Light/Dark, destaque índigo `#4F46E5`/`#818CF8` para o núcleo 80/20, slate discreto para `BAIXO_RISCO`, tipografia `Inter` + `JetBrains Mono`, `tabular-nums`, grid `4px`/`8px`, BottomNav `64px` mobile e Sidebar `240px` desktop)
- **Tela Plano (`US1`, `US6`)**: `plano_pareto_80_20/code.html` e `plano_pareto_80_20_mobile/code.html`
- **Tela Calendário (`US2`)**: `cronograma_c_clico_calend_rio/code.html` e `cronograma_c_clico_calend_rio_mobile/code.html`
- **Tela Hoje (`US3`)**: `hoje_execu_o_di_ria/code.html` e `hoje_execu_o_di_ria_mobile/code.html`
- **Modais de Check-in e Reagendamento (`US4`, `US5`)**: `check_in_reagendamento/code.html` e `check_in_reagendamento_mobile/code.html`

---

## Phase 1: Setup (Infraestrutura Compartilhada & Monorepo)

**Purpose**: Inicializar o monorepo (`backend/`, `frontend/`), a orquestração Docker Compose reproduzível e os tokens de design/PWA base.

- [x] T001 Criar estrutura raiz do monorepo, variáveis de ambiente e orquestração containerizada em `docker-compose.yml`, `.env.example` e `README.md` (serviços `postgres:16-alpine` com volume `cursocron_pgdata` e healthcheck `pg_isready`, `backend` porta `8080`, `frontend` porta `3000`). Pré-req: nenhum. Validação: `docker compose config` valida sem erros.
- [x] T002 [P] Inicializar projeto back-end Java 25 + Spring Boot 3.5+ (Maven) em `backend/pom.xml`, `backend/Dockerfile`, `backend/src/main/java/com/cursocron/CursoCronApplication.java`, `backend/src/main/resources/application.yml`, `backend/src/main/resources/application-docker.yml` e `backend/src/test/resources/application-test.yml` (dependências Spring Web, Data JPA, Validation, Actuator, Flyway Core/PostgreSQL, JUnit 5, AssertJ, Testcontainers PostgreSQL; `spring.jpa.hibernate.ddl-auto=validate`). Pré-req: T001. Validação: `cd backend && mvn test-compile` conclui com exit code 0.
- [x] T003 [P] Inicializar projeto front-end Next.js 15 (App Router) + TypeScript strict + Tailwind CSS + Vitest em `frontend/package.json`, `frontend/Dockerfile`, `frontend/next.config.ts` (`output: 'standalone'` e rewrite `/api/v1/*` para o back-end), `frontend/tsconfig.json`, `frontend/tailwind.config.ts` e `frontend/vitest.config.ts` (dependências React 19, Zod, Lucide React, Vitest, React Testing Library, jsdom). Pré-req: T001. Validação: `cd frontend && npm install && npm run lint && npx tsc --noEmit` executam sem erros.
- [x] T004 [P] Configurar tokens semânticos dual-mode Pareto 80/20 vs. Baixo Risco, tipografia (`Inter`, `JetBrains Mono`, `tabular-nums`) e PWA básico em `frontend/src/app/globals.css`, `frontend/src/app/manifest.ts` e `frontend/public/icons/icon-192.svg` + `frontend/public/icons/icon-512.svg`, seguindo `specs/001-pareto-study-mvp/design/stitch_pareto_study_planner_pwa/pareto_80_20_study_design_system.md`. Pré-req: T003. Validação: `cd frontend && npm run build` gera rota `/manifest.webmanifest` válida e classes de tokens compilam sem warnings.

---

## Phase 2: Foundational (Pré-requisitos Bloqueantes)

**Purpose**: Banco de dados versionado (Flyway + trigger de imutabilidade), núcleo de domínio Java 25 puro (zero imports de Spring/JPA), tratamento RFC 7807, harness de integração PostgreSQL e shell mobile-first com cliente HTTP tipado.

**⚠️ CRITICAL**: Nenhuma User Story deve iniciar antes da conclusão desta fase.

- [x] T005 Criar migração Flyway `backend/src/main/resources/db/migration/V1__create_plans_and_topics.sql` definindo tabelas, constraints e índice `idx_study_topics_plan_block_order` exatamente conforme `data-model.md` para `study_plans.id`, `study_plans.title`, `study_plans.target_exam`, `study_plans.status`, `study_plans.origin`, `study_plans.created_at`, `study_plans.updated_at`, `study_topics.id`, `study_topics.plan_id`, `study_topics.block`, `study_topics.subject`, `study_topics.title`, `study_topics.priority`, `study_topics.display_order`, `study_topics.recommended_action`, `study_topics.question_goal`, `study_topics.status`, `study_topics.archived`, `study_topics.created_at` e `study_topics.updated_at`. Pré-req: T002. Validação: aplicada com sucesso pelo Flyway no PostgreSQL 16 (verificado em T011).
- [x] T006 Criar migração Flyway `backend/src/main/resources/db/migration/V2__create_schedules_and_sessions.sql` definindo tabelas, constraints `CHECK`/`UNIQUE` e índices de `scheduled_sessions` exatamente conforme `data-model.md` para `cyclic_schedules.id`, `cyclic_schedules.plan_id`, `cyclic_schedules.name`, `cyclic_schedules.status`, `cyclic_schedules.start_date`, `cyclic_schedules.timezone`, `cyclic_schedules.available_days_mask`, `cyclic_schedules.slots_per_day`, `cyclic_schedules.projection_horizon_days`, `cyclic_schedules.created_at`, `cyclic_schedules.updated_at`, `schedule_cycle_slots.id`, `schedule_cycle_slots.schedule_id`, `schedule_cycle_slots.topic_id`, `schedule_cycle_slots.slot_order`, `schedule_slot_windows.id`, `schedule_slot_windows.schedule_id`, `schedule_slot_windows.slot_index`, `schedule_slot_windows.start_time`, `schedule_slot_windows.end_time`, `schedule_slot_windows.crosses_midnight`, `schedule_calendar_exceptions.id`, `schedule_calendar_exceptions.schedule_id`, `schedule_calendar_exceptions.exception_date`, `schedule_calendar_exceptions.exception_type`, `schedule_calendar_exceptions.reason`, `scheduled_sessions.id`, `scheduled_sessions.plan_id`, `scheduled_sessions.schedule_id`, `scheduled_sessions.topic_id`, `scheduled_sessions.scheduled_date`, `scheduled_sessions.slot_index`, `scheduled_sessions.planned_start_at`, `scheduled_sessions.planned_end_at`, `scheduled_sessions.cycle_round`, `scheduled_sessions.cycle_position`, `scheduled_sessions.is_reabsorbed`, `scheduled_sessions.reabsorbed_order`, `scheduled_sessions.status`, `scheduled_sessions.created_at` e `scheduled_sessions.updated_at`. Pré-req: T005. Validação: aplicada com sucesso pelo Flyway no PostgreSQL 16 (verificado em T011).
- [x] T007 Criar migração Flyway `backend/src/main/resources/db/migration/V3__create_immutable_execution_logs.sql` definindo tabela append-only `study_execution_logs`, constraints compostas, índices e trigger `prevent_execution_log_mutation()` (`BEFORE UPDATE OR DELETE`) exatamente conforme `data-model.md` para `study_execution_logs.id`, `study_execution_logs.plan_id`, `study_execution_logs.schedule_id`, `study_execution_logs.scheduled_session_id`, `study_execution_logs.topic_id`, `study_execution_logs.topic_subject_snapshot`, `study_execution_logs.topic_title_snapshot`, `study_execution_logs.topic_block_snapshot`, `study_execution_logs.schedule_name_snapshot`, `study_execution_logs.execution_source`, `study_execution_logs.planned_start_at`, `study_execution_logs.planned_end_at`, `study_execution_logs.actual_start_at`, `study_execution_logs.actual_end_at`, `study_execution_logs.recorded_at`, `study_execution_logs.outcome`, `study_execution_logs.questions_done`, `study_execution_logs.questions_correct`, `study_execution_logs.reschedule_strategy` e `study_execution_logs.resulting_topic_status`. Pré-req: T006. Validação: verificada por `ImmutableExecutionLogDbTriggerTest` em T011.
- [x] T008 [P] Criar os 12 enums canônicos e exceções semânticas de domínio puro (sem imports de Spring/JPA) em `backend/src/main/java/com/cursocron/domain/model/` (`PlanStatus.java`, `PlanOrigin.java`, `ParetoBlock.java`, `TopicPriority.java`, `TopicStatus.java`, `ScheduleStatus.java`, `CalendarExceptionType.java`, `SessionStatus.java`, `ExecutionSource.java`, `ExecutionOutcome.java`, `RescheduleStrategy.java`, `KpiScope.java`) e `backend/src/main/java/com/cursocron/domain/exception/` (`DomainValidationException.java`, `ResourceNotFoundException.java`, `HistoricalDataProtectedException.java`), aderentes à seção 2 de `data-model.md`. Pré-req: T002. Validação: `mvn test-compile` compila sem dependências externas em `domain/`.
- [x] T009 [P] Implementar as entidades de domínio puro (Java 25, imutabilidade/invariantes construtivas, zero imports de Spring/JPA) em `backend/src/main/java/com/cursocron/domain/model/` (`StudyPlan.java`, `StudyTopic.java`, `CyclicSchedule.java`, `ScheduleSlotWindow.java`, `ScheduleCalendarException.java`, `ScheduledSession.java`, `StudyExecutionLog.java`), respeitando todas as regras de campos e transições de estado definidas em `data-model.md` para `StudyPlan` (`study_plans.*`), `StudyTopic` (`study_topics.*`), `CyclicSchedule` (`cyclic_schedules.*` + `schedule_cycle_slots.*`), `ScheduleSlotWindow` (`schedule_slot_windows.*`), `ScheduleCalendarException` (`schedule_calendar_exceptions.*`), `ScheduledSession` (`scheduled_sessions.*`) e `StudyExecutionLog` (`study_execution_logs.*`). Pré-req: T008. Validação: `mvn test-compile` sem erros e validação de invariantes no construtor (ex.: rejeitar `plannedEndAt <= plannedStartAt` ou `questionsCorrect > questionsDone`).
- [x] T010 [P] Configurar wiring de beans de domínio, CORS e tratamento global de erros RFC 7807 (`ProblemDetail` com `code` e `fieldErrors` conforme `contracts/openapi.yaml`) em `backend/src/main/java/com/cursocron/infrastructure/config/DomainBeanConfig.java`, `backend/src/main/java/com/cursocron/infrastructure/config/WebCorsConfig.java` e `backend/src/main/java/com/cursocron/interfaces/rest/GlobalExceptionHandler.java`. Pré-req: T008. Validação: `DomainValidationException` → `400`, `MethodArgumentNotValidException` → `400` com `fieldErrors`, `ResourceNotFoundException` → `404`, `HistoricalDataProtectedException` → `409` (`application/problem+json`).
- [x] T011 Criar base de testes de integração com Testcontainers PostgreSQL 16 + Flyway + MockMvc em `backend/src/test/java/com/cursocron/integration/AbstractPostgresIntegrationTest.java` e teste de proteção física de imutabilidade em `backend/src/test/java/com/cursocron/integration/ImmutableExecutionLogDbTriggerTest.java`. Pré-req: T007, T010. Validação: `cd backend && mvn test -Dtest=ImmutableExecutionLogDbTriggerTest` confirma execução das migrações `V1..V3` e falha obrigatória (`restrict_violation`) ao tentar `UPDATE` ou `DELETE` em `study_execution_logs`.
- [x] T012 [P] Implementar cliente HTTP tipado, tipos de contrato aderentes a `contracts/openapi.yaml` e utilitários de data/fuso/formatação `pt-BR` em `frontend/src/lib/api/client.ts`, `frontend/src/lib/api/types.ts` e `frontend/src/lib/date/formatters.ts` (tratando `ProblemDetail`, fuso horário local IANA, `referenceDate`, números com separador de milhar/vírgula decimal `pt-BR` e períodos que cruzam meia-noite). Pré-req: T003. Validação: `cd frontend && npx tsc --noEmit` sem erros.
- [x] T013 [P] Implementar shell responsivo mobile-first (`BottomNav` fixo 4 abas `Hoje`/`Calendário`/`Plano`/`Histórico` em mobile e `Sidebar` 240px fixa em desktop, toggle Light/Dark e suporte PWA metadata) em `frontend/src/app/layout.tsx`, `frontend/src/components/layout/AppShell.tsx` e `frontend/src/components/layout/BottomNav.tsx`, alinhado a `specs/001-pareto-study-mvp/design/stitch_pareto_study_planner_pwa/pareto_80_20_study_design_system.md` e aos protótipos `hoje_execu_o_di_ria/code.html` e `plano_pareto_80_20/code.html`. Pré-req: T004, T012. Validação: `cd frontend && npm run build` sem erros e navegação funcional entre `/`, `/calendar`, `/plans` e `/history`.

**Checkpoint**: Fundação pronta — banco PostgreSQL/Flyway validado com trigger de imutabilidade, domínio puro compilando sem framework, ProblemDetail configurado e shell front-end responsivo operacional. As User Stories podem ser entregues incrementalmente a partir daqui.

---

## Phase 3: User Story 1 - Gestão Manual do Plano e Tópicos com Separação Pareto 80/20 (Priority: P1) 🎯 MVP

**Goal**: Entregar o contrato canônico de ingestão de planos desacoplado da origem (`PlanIngestionService` / `StudyPlanDraft` com `MANUAL` e suporte contratual a `AI_GENERATED`), o CRUD completo de Planos e Tópicos com particionamento estrito `PRINCIPAL` vs. `BAIXO_RISCO`, reordenação por bloco, proteção histórica (`409 Conflict` + arquivamento) e a tela `/plans` mobile-first.

**Independent Test**: Criar plano manual, cadastrar tópicos em `PRINCIPAL` e `BAIXO_RISCO`, reordenar dentro do bloco, mover bloco, editar campos, excluir tópico sem histórico e verificar bloqueio `409 Conflict` + arquivamento para tópico com histórico, validando separação visual Pareto 80/20 em mobile (`375×812`) e desktop (`1280×800`).

### Tests for User Story 1 ⚠️

> **NOTE: Escrever e executar estes testes primeiro (TDD), garantindo falha antes da implementação.**

- [x] T014 [P] [US1] Criar teste de contrato inicial de desacoplamento da origem em `backend/src/test/java/com/cursocron/contract/PlanOriginDecouplingContractTest.java` validando `PlanIngestionService.ingest(StudyPlanDraft)` para `PlanOrigin.MANUAL` e `PlanOrigin.AI_GENERATED` com validação de invariantes canônicas de `data-model.md` (`StudyPlanDraft.*`, `StudyTopicDraft.*`) e ausência de dependência do fluxo manual. Pré-req: T009. Validação: teste falha antes de T016/T019 e passa após a conclusão da US1.
- [x] T015 [P] [US1] Criar teste de integração `backend/src/test/java/com/cursocron/integration/PlanAndTopicFlowIntegrationTest.java` cobrindo todos os endpoints de `Plans` e `Topics` de `contracts/openapi.yaml` (criação `origin=MANUAL`, separação `principalTopics`/`lowRiskTopics`, reordenação `PATCH /plans/{id}/topics/reorder`, arquivamento de plano/tópico e bloqueio `409 Conflict` quando existir registro em `study_execution_logs`). Pré-req: T011. Validação: `cd backend && mvn test -Dtest=PlanAndTopicFlowIntegrationTest` passa integralmente após T021.

### Implementation for User Story 1

- [x] T016 [P] [US1] Criar contrato canônico de ingestão de planos em `backend/src/main/java/com/cursocron/domain/ingestion/StudyPlanDraft.java`, `backend/src/main/java/com/cursocron/domain/ingestion/StudyTopicDraft.java` e `backend/src/main/java/com/cursocron/domain/ingestion/PlanIngestionService.java`, aderentes a `contracts/domain-ports.md` e `data-model.md` (`StudyPlanDraft.title`, `StudyPlanDraft.targetExam`, `StudyPlanDraft.origin`, `StudyPlanDraft.topics`, `StudyTopicDraft.block`, `StudyTopicDraft.subject`, `StudyTopicDraft.title`, `StudyTopicDraft.priority`, `StudyTopicDraft.displayOrder`, `StudyTopicDraft.recommendedAction`, `StudyTopicDraft.questionGoal`). Pré-req: T009. Validação: `mvn test-compile` sem imports de Spring/JPA no pacote `domain.ingestion`.
- [x] T017 [P] [US1] Definir portas de repositório de Planos e Tópicos em `backend/src/main/java/com/cursocron/application/port/StudyPlanRepositoryPort.java` e `backend/src/main/java/com/cursocron/application/port/StudyTopicRepositoryPort.java` (incluindo consultas de verificação de histórico para proteção `FR-005`). Pré-req: T009. Validação: interfaces compilam sem dependência de entidades JPA.
- [x] T018 [US1] Implementar persistência JPA de Planos e Tópicos em `backend/src/main/java/com/cursocron/infrastructure/persistence/entity/StudyPlanJpaEntity.java`, `StudyTopicJpaEntity.java`, `repository/StudyPlanSpringDataRepository.java`, `repository/StudyTopicSpringDataRepository.java`, `mapper/StudyPlanPersistenceMapper.java`, `mapper/StudyTopicPersistenceMapper.java`, `adapter/StudyPlanRepositoryAdapter.java` e `adapter/StudyTopicRepositoryAdapter.java`. Pré-req: T005, T017. Validação: mapeamento passa `spring.jpa.hibernate.ddl-auto=validate` no Postgres (Testcontainers).
- [x] T019 [US1] Implementar serviços de aplicação em `backend/src/main/java/com/cursocron/application/usecase/DefaultPlanIngestionService.java` (porta única `PlanIngestionService`), `StudyPlanManagementService.java` e `StudyTopicManagementService.java` (CRUD, ordenação por `TopicPriority` + `display_order` em `PRINCIPAL`, reordenação por bloco, validação de proteção histórica `409 Conflict` / `HistoricalDataProtectedException` e arquivamento). Pré-req: T016, T018. Validação: `mvn test -Dtest=PlanOriginDecouplingContractTest` passa na camada de ingestão.
- [x] T020 [P] [US1] Criar DTOs REST com Bean Validation para Planos e Tópicos em `backend/src/main/java/com/cursocron/interfaces/rest/dto/` (`CreatePlanRequest.java`, `UpdatePlanRequest.java`, `UpdatePlanStatusRequest.java`, `CreateTopicRequest.java`, `UpdateTopicRequest.java`, `ReorderTopicsRequest.java`, `ArchiveTopicRequest.java`, `StudyPlanSummaryResponse.java`, `StudyPlanDetailResponse.java`, `StudyTopicResponse.java`) espelhando `contracts/openapi.yaml` (sem expor campo `origin` editável no `CreatePlanRequest`, mantendo `MANUAL` fixo na camada REST do MVP). Pré-req: T008. Validação: `mvn test-compile` sem erros.
- [x] T021 [US1] Implementar `backend/src/main/java/com/cursocron/interfaces/rest/PlanController.java` (`GET/POST /api/v1/plans`, `GET/PUT/DELETE /api/v1/plans/{planId}`, `PATCH /api/v1/plans/{planId}/status` — sempre construindo `StudyPlanDraft` com `PlanOrigin.MANUAL` e delegando a `PlanIngestionService`) e `backend/src/main/java/com/cursocron/interfaces/rest/TopicController.java` (`POST /api/v1/plans/{planId}/topics`, `PATCH /api/v1/plans/{planId}/topics/reorder`, `PUT/DELETE /api/v1/topics/{topicId}`, `PATCH /api/v1/topics/{topicId}/archive`). Pré-req: T019, T020. Validação: `cd backend && mvn test -Dtest=PlanAndTopicFlowIntegrationTest` passa 100%.
- [x] T022 [P] [US1] Implementar cliente de API e validação Zod para Planos e Tópicos em `frontend/src/lib/api/plans.ts` e `frontend/src/lib/validation/planSchemas.ts` (espelhando regras de `CreatePlanRequest`, `UpdatePlanRequest`, `CreateTopicRequest` e `UpdateTopicRequest` de `contracts/openapi.yaml`). Pré-req: T012. Validação: `cd frontend && npx tsc --noEmit` sem erros.
- [x] T023 [P] [US1] Implementar componentes de particionamento visual Pareto 80/20 e formulários modais em `frontend/src/components/plans/PrincipalBlockSection.tsx` (destaque primário, badges de prioridade `ALTA`/`MEDIA`/`BAIXA`, reordenação dentro do bloco e barra de progresso da meta), `frontend/src/components/plans/LowRiskBlockSection.tsx` (seção visualmente discreta `"Baixo Risco / Consulta Pontual"` abaixo do Bloco Principal), `frontend/src/components/plans/PlanFormDialog.tsx` e `frontend/src/components/plans/TopicFormDialog.tsx`, seguindo `specs/001-pareto-study-mvp/design/stitch_pareto_study_planner_pwa/plano_pareto_80_20/code.html` e `plano_pareto_80_20_mobile/code.html`. Pré-req: T013, T022. Validação: componentes compilam com `tsc --noEmit` e exibem separação visual estrita entre `PRINCIPAL` e `BAIXO_RISCO`.
- [x] T024 [US1] Implementar página completa de Gestão de Planos e Tópicos em `frontend/src/app/plans/page.tsx` integrando seleção/arquivamento de plano, criação/edição/reordenação de tópicos nos dois blocos, troca de bloco e tratamento amigável de `409 Conflict` oferecendo arquivamento do tópico/plano. Pré-req: T021, T023. Validação: fluxo manual ponta a ponta em `/plans` (mobile `375×812` e desktop `1280×800`) cria plano com 10 tópicos separados em `PRINCIPAL` e `BAIXO_RISCO` (`SC-001`, `SC-005`).

**Checkpoint**: User Story 1 funcional e validável independentemente — ingestão canônica desacoplada da origem, persistência PostgreSQL/Flyway e tela `/plans` com separação visual Pareto 80/20.

---

## Phase 4: User Story 2 - Gestão de Múltiplos Cronogramas Cíclicos e Eventos com Período no Calendário (Priority: P1)

**Goal**: Entregar o motor determinístico de projeção cíclica (`CyclicScheduleEngine`), suporte a múltiplos cronogramas ativos simultâneos (mesmo plano ou planos distintos), janelas de horário com suporte a virada de meia-noite, regras `FR-008` (excluir `DOMINADO`/`archived` e manter `BAIXO_RISCO` fora do ciclo padrão) e `FR-009` (reprojetar apenas `PENDENTE` futuro), edição individual de período com detecção visual de conflito de horário (`hasTimeConflict`), e a tela `/calendar` mobile-first.

**Independent Test**: Criar dois cronogramas simultâneos (ex.: Turno Manhã e Turno Noite, incluindo janela que cruza meia-noite `23:00–00:30` e exceção `BLOCKED`), ajustar o período de um evento futuro causando sobreposição proposital, verificar `hasTimeConflict = true` sem perda de eventos e reordenar slots confirmando que apenas `PENDENTE` futuro do cronograma editado muda.

### Tests for User Story 2 ⚠️

- [x] T025 [P] [US2] Criar testes unitários puros do motor de projeção cíclica em `backend/src/test/java/com/cursocron/domain/schedule/CyclicScheduleEngineTest.java` cobrindo: rotação determinística multi-slots, `available_days_mask`, exceções `BLOCKED`/`AVAILABLE`, virada de meia-noite (`crossesMidnight = true` → `plannedEndAt` em `D+1`), exclusão automática de tópicos `DOMINADO` e `archived` (`FR-008`), reativação de tópico, preservação 100% de sessões `CONCLUIDO`/`NAO_CONCLUIDO` em reprojeções (`FR-009`) e validação de cronograma sem dias disponíveis ou sem tópicos elegíveis. Pré-req: T009. Validação: `cd backend && mvn test -Dtest=CyclicScheduleEngineTest` passa em `< 1 s` após T028.
- [x] T026 [P] [US2] Criar teste unitário puro de detecção de sobreposição de horários em `backend/src/test/java/com/cursocron/domain/schedule/TimeConflictDetectionTest.java` cobrindo sobreposição parcial, total, eventos adjacentes (`end == start`, sem conflito), virada de meia-noite e conflito entre múltiplos cronogramas ativos. Pré-req: T009. Validação: `cd backend && mvn test -Dtest=TimeConflictDetectionTest` passa após T028.
- [x] T027 [P] [US2] Criar teste de integração `backend/src/test/java/com/cursocron/integration/MultipleSchedulesAndRescheduleIntegrationTest.java` (parte US2: `POST/GET/PUT/DELETE /schedules`, `PATCH /schedules/{id}/status`, `GET /sessions` com extensão automática de horizonte, `PATCH /sessions/{id}/period` com validação `fim > início`, `hasTimeConflict`, `409 Conflict` em exclusão de cronograma com histórico e impacto automático de mudar tópico para `DOMINADO`). Pré-req: T011, T021. Validação: `cd backend && mvn test -Dtest=MultipleSchedulesAndRescheduleIntegrationTest` passa após T033.

### Implementation for User Story 2

- [x] T028 [US2] Implementar contratos e motor determinístico de projeção cíclica e detecção de conflitos (Java 25 puro, sem Spring/JPA) em `backend/src/main/java/com/cursocron/domain/schedule/CyclicScheduleEngine.java`, `AvailableSlotTimeline.java`, `RescheduleOutcome.java` e `DefaultCyclicScheduleEngine.java` (`projectFutureSessions` e `detectTimeConflicts` completos; assinatura de `applyMissedSessionStrategy` pronta para preenchimento das 3 estratégias em US5), aderentes a `contracts/domain-ports.md` e `data-model.md`. Pré-req: T009. Validação: `cd backend && mvn test -Dtest=CyclicScheduleEngineTest,TimeConflictDetectionTest` passa 100%.
- [x] T029 [P] [US2] Definir portas de repositório de Cronogramas e Sessões em `backend/src/main/java/com/cursocron/application/port/CyclicScheduleRepositoryPort.java` e `backend/src/main/java/com/cursocron/application/port/ScheduledSessionRepositoryPort.java`. Pré-req: T009. Validação: interfaces compilam sem dependências JPA.
- [x] T030 [US2] Implementar persistência JPA de Cronogramas e Sessões em `backend/src/main/java/com/cursocron/infrastructure/persistence/entity/` (`CyclicScheduleJpaEntity.java`, `ScheduleCycleSlotJpaEntity.java`, `ScheduleSlotWindowJpaEntity.java`, `ScheduleCalendarExceptionJpaEntity.java`, `ScheduledSessionJpaEntity.java`), `repository/` (`CyclicScheduleSpringDataRepository.java`, `ScheduledSessionSpringDataRepository.java`), `mapper/` (`CyclicSchedulePersistenceMapper.java`, `ScheduledSessionPersistenceMapper.java`) e `adapter/` (`CyclicScheduleRepositoryAdapter.java`, `ScheduledSessionRepositoryAdapter.java`). Pré-req: T006, T029. Validação: passa `spring.jpa.hibernate.ddl-auto=validate` no Postgres (Testcontainers).
- [x] T031 [US2] Implementar `backend/src/main/java/com/cursocron/application/usecase/CyclicScheduleManagementService.java` (CRUD múltiplos cronogramas, validação de `slotWindows` cobrindo `0..slotsPerDay-1`, `topicId` pertencente ao `planId`, projeção inicial e extensão lazy em `GET /sessions`, pausar/reativar/arquivar preservando histórico, exclusão com proteção `409 Conflict`, edição `PATCH /sessions/{sessionId}/period` bloqueada para sessões terminais, e gancho em `StudyTopicManagementService.java` para reprojetar cronogramas ativos quando um tópico muda para/de `DOMINADO` ou é arquivado). Pré-req: T019, T028, T030. Validação: regras de reprojeção isoladas por `scheduleId` verificadas em T027.
- [x] T032 [P] [US2] Criar DTOs REST de Cronogramas e Sessões com Bean Validation em `backend/src/main/java/com/cursocron/interfaces/rest/dto/` (`SlotWindowDto.java`, `CalendarExceptionDto.java`, `CreateScheduleRequest.java`, `UpdateScheduleRequest.java`, `UpdateScheduleStatusRequest.java`, `CyclicScheduleResponse.java`, `CyclicScheduleDetailResponse.java`, `UpdateSessionPeriodRequest.java`, `ScheduledSessionResponse.java`) conforme `contracts/openapi.yaml`. Pré-req: T008. Validação: `mvn test-compile` sem erros.
- [x] T033 [US2] Implementar `backend/src/main/java/com/cursocron/interfaces/rest/ScheduleController.java` (`GET/POST /api/v1/schedules`, `GET/PUT/DELETE /api/v1/schedules/{scheduleId}`, `PATCH /api/v1/schedules/{scheduleId}/status`) e `backend/src/main/java/com/cursocron/interfaces/rest/SessionController.java` (`GET /api/v1/sessions`, `PATCH /api/v1/sessions/{sessionId}/period`) e registrar `DefaultCyclicScheduleEngine` em `DomainBeanConfig.java`. Pré-req: T031, T032. Validação: `cd backend && mvn test -Dtest=MultipleSchedulesAndRescheduleIntegrationTest` passa 100%.
- [x] T034 [P] [US2] Implementar cliente de API e validação Zod de Cronogramas e Sessões em `frontend/src/lib/api/schedules.ts`, `frontend/src/lib/api/sessions.ts` e `frontend/src/lib/validation/scheduleSchemas.ts` (validando `fim > início` ou `crossesMidnight`, mínimo 1 dia disponível e mínimo 1 tópico no ciclo). Pré-req: T012. Validação: `cd frontend && npx tsc --noEmit` sem erros.
- [x] T035 [P] [US2] Implementar componentes de gestão de múltiplos cronogramas e agenda com alertas de conflito em `frontend/src/components/calendar/ScheduleManagerPanel.tsx` (criar/editar/pausar/arquivar cronogramas, builder de ordem dos slots pré-selecionando apenas `PRINCIPAL` elegíveis e permitindo inclusão explícita de `BAIXO_RISCO`, dias da semana, exceções e faixas de horário), `frontend/src/components/calendar/CalendarAgendaView.tsx` (visão diária/semanal/mensal mobile-first com filtros por cronograma e destaque visual de `hasTimeConflict`) e `frontend/src/components/calendar/EditSessionPeriodDialog.tsx`, seguindo `specs/001-pareto-study-mvp/design/stitch_pareto_study_planner_pwa/cronograma_c_clico_calend_rio/code.html` e `cronograma_c_clico_calend_rio_mobile/code.html`. Pré-req: T013, T034. Validação: `cd frontend && npx tsc --noEmit` sem erros.
- [x] T036 [US2] Implementar página `/calendar` em `frontend/src/app/calendar/page.tsx` conectando `ScheduleManagerPanel`, `CalendarAgendaView` e `EditSessionPeriodDialog` à API REST. Pré-req: T033, T035. Validação: criação de 2 cronogramas simultâneos, edição de período de evento com destaque de sobreposição e navegação mensal funcionando em `375×812` e `1280×800`.

**Checkpoint**: User Stories 1 e 2 funcionais — múltiplos cronogramas cíclicos projetados como eventos datados com horário no calendário, com detecção de conflitos e reprojeção não destrutiva.

---

## Phase 5: User Story 3 - Tela do Dia com Execução Guiada e KPIs Determinísticos (Priority: P1)

**Goal**: Entregar o calculador determinístico `ParetoKpiCalculator` (isolamento padrão `PRINCIPAL` vs. alternância explícita `CONSOLIDADO`, teto individual `min(realizadas_i, meta_i)`, zero `NaN`/divisão por zero), a camada de leitura/agregação sobre `study_execution_logs`, os endpoints `GET /plans/{planId}/kpis` e `GET /today`, e a Tela do Dia `/` mobile-first.

**Independent Test**: Abrir `/` com plano ativo sem execuções (`0` questões e `Meta Total = 0` → zeros seguros sem `NaN`), com execuções em `PRINCIPAL` e `BAIXO_RISCO` (confirmando isolamento padrão `PRINCIPAL` e alternância `CONSOLIDADO`), com eventos do dia em ordem cronológica, pendências em atraso (`overdueSessions`) e dia de folga exibindo `nextUpcomingSession`.

### Tests for User Story 3 ⚠️

- [x] T037 [P] [US3] Criar teste unitário puro `backend/src/test/java/com/cursocron/domain/kpi/ParetoKpiCalculatorTest.java` cobrindo: isolamento padrão `KpiScope.PRINCIPAL`, modo `KpiScope.CONSOLIDADO`, fórmula com teto individual `min(realizadas_i, meta_i)` quando tópico ultrapassa a meta (`FR-011`), `questoesRealizadas = 0` (`hasAnsweredQuestions = false`, `mediaAcertosPercent = 0.0`), `metaTotalQuestoes = 0` (`progressoGeralPercent = 0.0`), tópicos arquivados com histórico preservado, arredondamento `BigDecimal` (`scale = 1, HALF_UP`), e rejeição (`DomainValidationException`) de valores negativos ou `questionsCorrect > questionsDone`. Pré-req: T009. Validação: `cd backend && mvn test -Dtest=ParetoKpiCalculatorTest` passa em `< 1 s` após T040.
- [x] T038 [P] [US3] Criar teste de integração `backend/src/test/java/com/cursocron/integration/TodayDashboardAndKpisIntegrationTest.java` cobrindo `GET /api/v1/plans/{planId}/kpis` (`scope` default `PRINCIPAL` e `CONSOLIDADO`) e `GET /api/v1/today` (`planId`, `scheduleId`, `scope`, `referenceDate`, `timezone`, ordenação cronológica de `todaySessions`, `overdueSessions` em atraso, `recentExecutions`, `hasTimeConflict` e `nextUpcomingSession` em dia livre). Pré-req: T011, T033. Validação: `cd backend && mvn test -Dtest=TodayDashboardAndKpisIntegrationTest` passa após T045.
- [x] T039 [P] [US3] Criar teste unitário de front-end `frontend/src/tests/KpiHeaderGrid.test.tsx` (Vitest + React Testing Library) validando renderização dos 4 KPIs com `tabular-nums`, formatação `pt-BR`, badge explícito `"Bloco Principal (80/20)"`, alternância para `"Consolidado"` e renderização segura quando zerado (`0` e `0%`/`—`, nunca `NaN`). Pré-req: T003. Validação: `cd frontend && npm test -- KpiHeaderGrid` passa após T047.

### Implementation for User Story 3

- [x] T040 [P] [US3] Implementar calculador determinístico puro de KPIs Pareto 80/20 em `backend/src/main/java/com/cursocron/domain/kpi/TopicMetricsInput.java`, `ParetoKpiSnapshot.java`, `ParetoKpiCalculator.java` e `DefaultParetoKpiCalculator.java`, seguindo `contracts/domain-ports.md` e a seção 5 de `data-model.md`. Pré-req: T009. Validação: `cd backend && mvn test -Dtest=ParetoKpiCalculatorTest` passa 100% e pacote `domain.kpi` possui zero imports de Spring/JPA.
- [x] T041 [P] [US3] Definir porta de repositório append-only de histórico em `backend/src/main/java/com/cursocron/application/port/StudyExecutionLogRepositoryPort.java` (apenas inclusão e consultas: agregação `SUM(questions_done)` / `SUM(questions_correct)` por tópico para `outcome = CONCLUIDO`, histórico recente por tópico, verificação de existência por `planId`/`topicId`/`scheduleId` e paginação filtrada — sem métodos `update` ou `delete`). Pré-req: T009. Validação: interface compila sem métodos destrutivos.
- [x] T042 [US3] Implementar persistência JPA append-only de `study_execution_logs` em `backend/src/main/java/com/cursocron/infrastructure/persistence/entity/StudyExecutionLogJpaEntity.java`, `repository/StudyExecutionLogSpringDataRepository.java` (incluindo projeção SQL agregada por `topic_id` indexada em `idx_exec_log_plan_topic_outcome`), `mapper/StudyExecutionLogPersistenceMapper.java` e `adapter/StudyExecutionLogRepositoryAdapter.java`. Pré-req: T007, T041. Validação: passa `spring.jpa.hibernate.ddl-auto=validate` no Postgres e consultas agregadas executam sem erro.
- [x] T043 [US3] Implementar `backend/src/main/java/com/cursocron/application/usecase/PlanKpiQueryService.java` e `backend/src/main/java/com/cursocron/application/usecase/TodayDashboardService.java` (usando `ParetoKpiCalculator` registrado em `DomainBeanConfig.java`, aplicando `KpiScope.PRINCIPAL` como padrão, derivando contadores por tópico em `StudyPlanManagementService` / `StudyTopicManagementService` e montando `TodayDashboardResponse` respeitando `referenceDate` e `timezone`). Pré-req: T031, T040, T042. Validação: `GET /plans/{id}` e `GET /today` derivam 100% dos totais de `study_execution_logs` (`SC-003`).
- [x] T044 [P] [US3] Criar DTOs REST de KPIs e Tela do Dia em `backend/src/main/java/com/cursocron/interfaces/rest/dto/PlanKpisResponse.java`, `ExecutionLogResponse.java` e `TodayDashboardResponse.java` conforme `contracts/openapi.yaml`. Pré-req: T008. Validação: `mvn test-compile` sem erros.
- [x] T045 [US3] Expor endpoint `GET /api/v1/plans/{planId}/kpis` em `backend/src/main/java/com/cursocron/interfaces/rest/PlanController.java` (enriquecendo também `GET /plans/{planId}` com `kpis` e contadores derivados reais) e criar `backend/src/main/java/com/cursocron/interfaces/rest/TodayController.java` (`GET /api/v1/today`). Pré-req: T043, T044. Validação: `cd backend && mvn test -Dtest=TodayDashboardAndKpisIntegrationTest` passa 100%.
- [x] T046 [P] [US3] Implementar cliente de API da Tela do Dia e KPIs em `frontend/src/lib/api/today.ts` (incluindo detecção automática de `referenceDate` e `timezone` do dispositivo). Pré-req: T012. Validação: `cd frontend && npx tsc --noEmit` sem erros.
- [x] T047 [P] [US3] Implementar componentes de KPIs e cabeçalho de foco em `frontend/src/components/layout/PlanFocusSelector.tsx`, `frontend/src/components/kpi/KpiHeaderGrid.tsx` (grid 2×2 mobile / 4×1 desktop com `tabular-nums`, zero `NaN` e sem campos editáveis de totais) e `frontend/src/components/kpi/KpiScopeToggle.tsx` (pill explícita `Bloco Principal (80/20)` vs. `Consolidado`), seguindo `specs/001-pareto-study-mvp/design/stitch_pareto_study_planner_pwa/hoje_execu_o_di_ria/code.html` e `hoje_execu_o_di_ria_mobile/code.html`. Pré-req: T013, T046. Validação: `cd frontend && npm test -- KpiHeaderGrid` passa 100%.
- [x] T048 [P] [US3] Implementar componentes operacionais do dia em `frontend/src/components/today/SessionEventCard.tsx` (Hero Action Card com horário previsto, alerta de conflito, nome do cronograma, Matéria, Assunto, Bloco, Prioridade, callout da Ação Recomendada, progresso/acertos do tópico e resumo de `recentExecutions`) e `frontend/src/components/today/OverdueSessionsBanner.tsx` (lista cronológica explícita de pendências de datas anteriores — `FR-019`), seguindo `specs/001-pareto-study-mvp/design/stitch_pareto_study_planner_pwa/hoje_execu_o_di_ria/code.html` e `hoje_execu_o_di_ria_mobile/code.html`. Pré-req: T013, T046. Validação: `cd frontend && npx tsc --noEmit` sem erros.
- [x] T049 [US3] Implementar a Tela do Dia em `frontend/src/app/page.tsx` integrando `PlanFocusSelector`, `KpiScopeToggle`, `KpiHeaderGrid`, filtro por cronograma ativo, `OverdueSessionsBanner`, lista cronológica de `SessionEventCard` e estado explícito de dia livre exibindo `nextUpcomingSession` e atalho para consulta pontual. Pré-req: T045, T047, T048. Validação: abertura de `/` em mobile (`375×812`) exibe imediatamente os 4 KPIs em `PRINCIPAL` e os eventos de hoje sem scroll excessivo (`SC-005`).

**Checkpoint**: User Stories 1, 2 e 3 funcionais — plano Pareto 80/20, múltiplos cronogramas no calendário e Tela do Dia guiada com 4 KPIs determinísticos.

---

## Phase 6: User Story 4 - Check-in Diário de Sessão Concluída (Priority: P1)

**Goal**: Fechar o ciclo diário permitindo concluir sessões `PENDENTE` (de hoje ou retroativas) com registro imutável append-only (data/hora efetiva pré-preenchida, questões feitas `>= 0`, acertos `<= feitas`, suporte a `0` questões para teoria/revisão e atualização do status do tópico para `EM_ANDAMENTO` ou `DOMINADO`), recálculo imediato de KPIs e check-in mobile em `<= 3` interações (`< 20s`).

**Independent Test**: Concluir uma sessão pendente com `30` questões / `24` acertos, concluir outra com `0` questões / `0` acertos (preservando taxa anterior sem divisão por zero), tentar enviar `acertos > feitas` e `fim <= início` (bloqueado com `400`), marcar tópico como `DOMINADO` (saindo das projeções futuras) e provar `SC-006` executando o fluxo completo a partir de um plano `AI_GENERATED`.

### Tests for User Story 4 ⚠️

- [x] T050 [P] [US4] Expandir `backend/src/test/java/com/cursocron/integration/TodayDashboardAndKpisIntegrationTest.java` com testes de integração de `POST /api/v1/sessions/{sessionId}/complete` (questões/acertos normais, `0` questões teoria/revisão, transição `NAO_INICIADO -> EM_ANDAMENTO`, marcação `DOMINADO` removendo projeções futuras pendentes, validações `400` para `acertos > feitas` / `fim <= início`, e `409 Conflict` ao tentar concluir sessão já encerrada). Pré-req: T038. Validação: `cd backend && mvn test -Dtest=TodayDashboardAndKpisIntegrationTest` passa após T054.
- [x] T051 [P] [US4] Expandir `backend/src/test/java/com/cursocron/contract/PlanOriginDecouplingContractTest.java` cobrindo o cenário completo `SC-006`: ingerir `StudyPlanDraft` com `PlanOrigin.AI_GENERATED` via `PlanIngestionService`, projetar cronograma cíclico, consultar `TodayDashboardService`, realizar check-in `CONCLUIDO` e validar `ParetoKpiSnapshot` sem passar pela API/UI manual. Pré-req: T014, T045. Validação: `cd backend && mvn test -Dtest=PlanOriginDecouplingContractTest` passa integralmente após T054.
- [x] T052 [P] [US4] Criar teste unitário de front-end `frontend/src/tests/CheckInBottomSheet.test.tsx` (Vitest + React Testing Library) validando pré-preenchimento automático do período da sessão, aceitação de `0` questões, preview instantâneo da taxa de acertos, bloqueio imediato de `acertos > feitas` e `fim <= início`, seleção de status (`EM_ANDAMENTO`/`DOMINADO`) e conclusão em `<= 3` interações (`SC-002`). Pré-req: T003. Validação: `cd frontend && npm test -- CheckInBottomSheet` passa após T056.

### Implementation for User Story 4

- [x] T053 [US4] Implementar `backend/src/main/java/com/cursocron/application/usecase/SessionExecutionService.java` (método transacional `completeSession`: validar sessão `PENDENTE`, `actualEndAt > actualStartAt`, `0 <= questionsCorrect <= questionsDone`, gravar `StudyExecutionLog` imutável com `executionSource = SCHEDULED_SESSION` e snapshots de tópico/cronograma conforme `data-model.md`, atualizar sessão para `CONCLUIDO`, atualizar status do tópico, reprojetar cronogramas ativos caso mude para `DOMINADO` e recalcular `principalKpis` + `consolidatedKpis`). Pré-req: T031, T043. Validação: regras transacionais e snapshots verificados por T050 e T051.
- [x] T054 [US4] Criar DTOs `backend/src/main/java/com/cursocron/interfaces/rest/dto/CompleteSessionRequest.java` e `CheckInResultResponse.java` e expor `POST /api/v1/sessions/{sessionId}/complete` em `backend/src/main/java/com/cursocron/interfaces/rest/SessionController.java` conforme `contracts/openapi.yaml`. Pré-req: T053. Validação: `cd backend && mvn test -Dtest=TodayDashboardAndKpisIntegrationTest,PlanOriginDecouplingContractTest` passam 100%.
- [x] T055 [P] [US4] Adicionar validação Zod de check-in em `frontend/src/lib/validation/executionSchemas.ts` e mutation `completeSession` em `frontend/src/lib/api/sessions.ts`. Pré-req: T034. Validação: `cd frontend && npx tsc --noEmit` sem erros.
- [x] T056 [US4] Implementar `frontend/src/components/today/CheckInBottomSheet.tsx` (alinhado ao Modal A `"Registrar Estudo"` de `specs/001-pareto-study-mvp/design/stitch_pareto_study_planner_pwa/check_in_reagendamento/code.html` e `check_in_reagendamento_mobile/code.html`, com período pré-preenchido, banner de acurácia em tempo real com `tabular-nums`, pills `EM_ANDAMENTO`/`DOMINADO` e botão primário de confirmação) e integrá-lo a `frontend/src/app/page.tsx` (cards de hoje e `OverdueSessionsBanner`) atualizando os 4 KPIs e o estado do card imediatamente após o check-in. Pré-req: T049, T054, T055. Validação: `cd frontend && npm test -- CheckInBottomSheet` passa e fluxo mobile (`375×812`) conclui check-in em `<= 3` toques e `< 20s` (`SC-002`).

**Checkpoint**: Todos os fluxos **P1** (Core MVP) completos e validáveis ponta a ponta — cadastro Pareto 80/20, múltiplos cronogramas no calendário, Tela do Dia com KPIs determinísticos, check-in rápido em histórico imutável e contrato `AI_GENERATED` comprovado.

---

## Phase 7: User Story 5 - Tratamento de Dia Não Concluído com 3 Estratégias Determinísticas (Priority: P2)

**Goal**: Entregar a resiliência do cronograma cíclico implementando e validando as 3 estratégias determinísticas de sessão não concluída — **`PUSH_QUEUE` (Empurrar fila +1 dia)**, **`REABSORB_CIRCULAR` (Reabsorver no ciclo / Fila Circular)** e **`KEEP_AS_IS` (Manter como está)** — sempre gravando histórico imutável append-only, isolando o cronograma afetado e oferecendo escolha explícita com explicação clara na interface mobile-first.

**Independent Test**: Sobre um estado determinístico com sessões passadas encerradas, dias de folga e um segundo cronograma ativo, executar cada uma das 3 estratégias sobre sessões `PENDENTE` (de hoje e atrasadas), confirmando 100% de determinismo, 0 alterações em registros passados ou em outros cronogramas e comportamento exato de cascata vs. fila circular vs. manter como está.

### Tests for User Story 5 ⚠️

- [ ] T057 [P] [US5] Criar teste unitário puro `backend/src/test/java/com/cursocron/domain/schedule/PushQueueStrategyTest.java` cobrindo `PUSH_QUEUE`: deslocamento `+1` slot/dia em cascata exclusivo do cronograma alvo, salto sobre dias indisponíveis (`available_days_mask`) e exceções `BLOCKED`, preservação 100% de sessões `CONCLUIDO`/`NAO_CONCLUIDO`, pendência retroativa nunca agendando antes de `referenceDate`, e determinismo 100% idêntico em execuções repetidas (`SC-004`). Pré-req: T028. Validação: `cd backend && mvn test -Dtest=PushQueueStrategyTest` passa após T062.
- [ ] T058 [P] [US5] Criar teste unitário puro `backend/src/test/java/com/cursocron/domain/schedule/ReabsorbCircularStrategyTest.java` cobrindo `REABSORB_CIRCULAR`: alocação no primeiro slot livre da volta atual (`cycleRound`) ou ao final da volta atual mantendo 100% intactas as datas/horários já atribuídos na volta corrente (sem efeito dominó), preservação da ordem relativa FIFO (`reabsorbedOrder`) quando múltiplos tópicos do mesmo dia são reabsorvidos, e reprojeção limpa apenas das voltas futuras (`cycleRound > S.cycleRound`). Pré-req: T028. Validação: `cd backend && mvn test -Dtest=ReabsorbCircularStrategyTest` passa após T062.
- [ ] T059 [P] [US5] Criar teste unitário puro `backend/src/test/java/com/cursocron/domain/schedule/KeepAsIsStrategyTest.java` cobrindo `KEEP_AS_IS`: encerramento da sessão alvo como `NAO_CONCLUIDO`, geração de `StudyExecutionLog` com `questionsDone = 0`, `questionsCorrect = 0` e `rescheduleStrategy = KEEP_AS_IS`, mantendo listas `sessionsToRemove` e `sessionsToCreateOrUpdate` vazias (zero alteração em sessões futuras). Pré-req: T028. Validação: `cd backend && mvn test -Dtest=KeepAsIsStrategyTest` passa após T062.
- [ ] T060 [P] [US5] Expandir `backend/src/test/java/com/cursocron/integration/MultipleSchedulesAndRescheduleIntegrationTest.java` com cenários de integração de `POST /api/v1/sessions/{sessionId}/miss` para as 3 estratégias sobre PostgreSQL 16, validando persistência do log imutável, preservação de histórico anterior, isolamento entre dois cronogramas ativos e erro `409 Conflict` em sessão já encerrada. Pré-req: T027, T054. Validação: `cd backend && mvn test -Dtest=MultipleSchedulesAndRescheduleIntegrationTest` passa após T064.
- [ ] T061 [P] [US5] Criar teste unitário de front-end `frontend/src/tests/MissedSessionModal.test.tsx` (Vitest + React Testing Library) validando renderização obrigatória das 3 opções (`Empurrar fila (+1 dia)`, `Reabsorver no ciclo (Fila Circular)` e `Manter como está`) com explicação clara do efeito de cada uma, bloqueio de confirmação sem seleção e disparo correto da estratégia selecionada. Pré-req: T003. Validação: `cd frontend && npm test -- MissedSessionModal` passa após T066.

### Implementation for User Story 5

- [ ] T062 [US5] Implementar algoritmo determinístico `applyMissedSessionStrategy` para `PUSH_QUEUE`, `REABSORB_CIRCULAR` e `KEEP_AS_IS` em `backend/src/main/java/com/cursocron/domain/schedule/DefaultCyclicScheduleEngine.java` (garantindo que `RescheduleOutcome.sessionsToRemove` contenha exclusivamente sessões futuras `PENDENTE` do cronograma alvo e que `immutableLogEntry` respeite todas as constraints de `study_execution_logs` em `data-model.md`). Pré-req: T028. Validação: `cd backend && mvn test -Dtest=PushQueueStrategyTest,ReabsorbCircularStrategyTest,KeepAsIsStrategyTest` passam 100% em `< 1 s`.
- [ ] T063 [US5] Implementar método transacional `missSession` em `backend/src/main/java/com/cursocron/application/usecase/SessionExecutionService.java` (validando sessão `PENDENTE`, invocando `CyclicScheduleEngine.applyMissedSessionStrategy`, persistindo `StudyExecutionLog` append-only, atualizando sessão alvo para `NAO_CONCLUIDO` e substituindo apenas as sessões futuras `PENDENTE` do cronograma afetado). Pré-req: T053, T062. Validação: atomicidade e integridade histórica validadas em T060.
- [ ] T064 [US5] Criar DTOs `backend/src/main/java/com/cursocron/interfaces/rest/dto/MissSessionRequest.java` e `MissSessionResultResponse.java` e expor `POST /api/v1/sessions/{sessionId}/miss` em `backend/src/main/java/com/cursocron/interfaces/rest/SessionController.java` conforme `contracts/openapi.yaml`. Pré-req: T063. Validação: `cd backend && mvn test -Dtest=MultipleSchedulesAndRescheduleIntegrationTest` passa 100%.
- [ ] T065 [P] [US5] Adicionar mutation `missSession` em `frontend/src/lib/api/sessions.ts` e schema Zod de `MissSessionRequest` em `frontend/src/lib/validation/executionSchemas.ts`. Pré-req: T055. Validação: `cd frontend && npx tsc --noEmit` sem erros.
- [ ] T066 [US5] Implementar `frontend/src/components/today/MissedSessionModal.tsx` (alinhado ao Modal B `"Reagendamento de Dia Não Concluído"` de `specs/001-pareto-study-mvp/design/stitch_pareto_study_planner_pwa/check_in_reagendamento/code.html` e `check_in_reagendamento_mobile/code.html`, exibindo os 3 cartões de estratégia com explicação do impacto e garantia de preservação do histórico) e integrá-lo em `frontend/src/app/page.tsx` (`SessionEventCard` e `OverdueSessionsBanner`) e `frontend/src/app/calendar/page.tsx`. Pré-req: T056, T064, T065. Validação: `cd frontend && npm test -- MissedSessionModal` passa e as 3 estratégias atualizam agenda e histórico em tempo real.

**Checkpoint**: User Story 5 funcional — tratamento determinístico de imprevistos com as 3 estratégias testadas unitariamente e integradas à Tela do Dia e ao Calendário, com 100% de preservação histórica.

---

## Phase 8: User Story 6 - Consulta Pontual de Tópicos de Baixo Risco e Histórico de Estudo (Priority: P3)

**Goal**: Completar o fluxo de consulta pontual avulsa (`PUNCTUAL_STUDY`) para tópicos de `BAIXO_RISCO` (sem contaminar os KPIs padrão `PRINCIPAL`, refletindo somente ao ativar `CONSOLIDADO`) e entregar a tela `/history` exibindo o histórico cronológico imutável com filtros por tópico, cronograma e desfecho.

**Independent Test**: Registrar consulta pontual em um tópico `BAIXO_RISCO`, confirmar que os KPIs `PRINCIPAL` permanecem inalterados e os KPIs `CONSOLIDADO` aumentam exatamente conforme os números informados, e consultar `/history` filtrando por tópico, cronograma e desfecho (`CONCLUIDO`/`NAO_CONCLUIDO`), confirmando preservação dos snapshots após renomear/arquivar tópico.

### Tests for User Story 6 ⚠️

- [ ] T067 [P] [US6] Criar teste de integração `backend/src/test/java/com/cursocron/integration/PunctualStudyAndHistoryIntegrationTest.java` cobrindo `POST /api/v1/topics/{topicId}/punctual-check-ins` (gravação `executionSource = PUNCTUAL_STUDY`, isolamento `PRINCIPAL` vs. impacto em `CONSOLIDADO`, validação de período e acertos) e `GET /api/v1/plans/{planId}/history` (filtros `topicId`, `scheduleId`, `outcome`, paginação `page`/`size` e legibilidade de snapshots após renomeação/arquivamento). Pré-req: T011, T054. Validação: `cd backend && mvn test -Dtest=PunctualStudyAndHistoryIntegrationTest` passa após T070.

### Implementation for User Story 6

- [ ] T068 [US6] Implementar método transacional `recordPunctualStudy` em `backend/src/main/java/com/cursocron/application/usecase/SessionExecutionService.java` (gravando `StudyExecutionLog` com `executionSource = PUNCTUAL_STUDY`, `scheduleId = null`, `scheduledSessionId = null`, `outcome = CONCLUIDO`, snapshots de tópico, atualização do status do tópico e recálculo de `principalKpis` + `consolidatedKpis`). Pré-req: T053. Validação: constraints compostas de `study_execution_logs` em `data-model.md` satisfeitas no Postgres.
- [ ] T069 [P] [US6] Criar DTOs `backend/src/main/java/com/cursocron/interfaces/rest/dto/PunctualCheckInRequest.java` e `ExecutionLogPageResponse.java` conforme `contracts/openapi.yaml`. Pré-req: T044. Validação: `mvn test-compile` sem erros.
- [ ] T070 [US6] Expor `POST /api/v1/topics/{topicId}/punctual-check-ins` em `backend/src/main/java/com/cursocron/interfaces/rest/TopicController.java` e implementar `backend/src/main/java/com/cursocron/interfaces/rest/HistoryController.java` (`GET /api/v1/plans/{planId}/history`). Pré-req: T068, T069. Validação: `cd backend && mvn test -Dtest=PunctualStudyAndHistoryIntegrationTest` passa 100%.
- [ ] T071 [P] [US6] Implementar cliente de API de histórico e consulta pontual em `frontend/src/lib/api/history.ts` e `frontend/src/components/plans/PunctualStudySheet.tsx` (bottom-sheet/modal mobile-first pré-preenchido com data/hora atual, questões, acertos e status, integrado à seção `LowRiskBlockSection.tsx` em `/plans` e ao atalho de dia livre em `/`). Pré-req: T024, T049, T055. Validação: `cd frontend && npx tsc --noEmit` sem erros.
- [ ] T072 [US6] Implementar página `/history` em `frontend/src/app/history/page.tsx` com linha do tempo cronológica de registros imutáveis (exibindo data/hora, período `início–fim`, cronograma ou badge `"Consulta Pontual"`, tópico, bloco Pareto, desfecho `CONCLUIDO`/`NAO_CONCLUIDO`, questões/acertos com `tabular-nums`, estratégia aplicada quando não concluído, filtros por tópico/cronograma/desfecho e paginação). Pré-req: T070, T071. Validação: histórico exibe fielmente sessões concluídas, não concluídas e consultas pontuais em mobile (`375×812`) e desktop (`1280×800`).

**Checkpoint**: Todas as User Stories (`US1`–`US6`) implementadas e testáveis de forma independente.

---

## Phase 9: Polish & Cross-Cutting Concerns

**Purpose**: Verificação final de governança constitucional, paridade visual mobile-first com o design system, build containerizado completo e execução do roteiro `quickstart.md`.

- [ ] T073 [P] Adicionar teste de fronteira arquitetural em `backend/src/test/java/com/cursocron/contract/DomainBoundaryTest.java` verificando que nenhuma classe em `com.cursocron.domain.*` importa pacotes `org.springframework.*` ou `jakarta.persistence.*` e que `domain.schedule` e `domain.kpi` não referenciam `PlanOrigin` (Princípio I). Pré-req: T062, T040. Validação: `cd backend && mvn test -Dtest=DomainBoundaryTest` passa 100%.
- [ ] T074 [P] Realizar revisão de acessibilidade, estados vazios/loading/erro e fidelidade visual mobile-first (`375×812` e `1280×800`, Light e Dark mode) em `frontend/src/app/` e `frontend/src/components/` confrontando com `specs/001-pareto-study-mvp/design/stitch_pareto_study_planner_pwa/pareto_80_20_study_design_system.md` e os 4 protótipos HTML (verificando contraste Pareto 80/20 vs. Baixo Risco, `tabular-nums`, ausência de emojis como ícones e check-in em `<= 3` interações). Pré-req: T024, T036, T049, T056, T066, T072. Validação: `cd frontend && npm test && npm run lint && npm run build` passam com zero erros.
- [ ] T075 Executar suíte completa de verificação end-to-end e containerização descrita em `specs/001-pareto-study-mvp/quickstart.md` (`cd backend && mvn verify`, `cd frontend && npm test && npm run build`, `docker compose up --build -d`, verificação de `GET /actuator/health`, `GET /manifest.webmanifest` e dos 5 cenários manuais de aceite `SC-001` a `SC-006`), atualizando comandos finais em `README.md`. Pré-req: T073, T074. Validação: todos os testes automatizados verdes, containers saudáveis e todos os 6 critérios de sucesso (`SC-001`..`SC-006`) confirmados.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup — T001..T004)**: Sem dependências externas; inicia imediatamente.
- **Phase 2 (Foundational — T005..T013)**: Depende de Phase 1 — **BLOQUEIA** todas as User Stories (`US1`..`US6`).
- **Phase 3 (US1 — T014..T024)**: Depende de Phase 2. Estabelece o contrato de planos e tópicos (`StudyPlan`, `StudyTopic`, `PlanIngestionService`).
- **Phase 4 (US2 — T025..T036)**: Depende de Phase 2 e dos repositórios/serviços de Planos/Tópicos de US1 (`T019`, `T021`) para vincular slots de ciclo a tópicos do plano e reagir a `DOMINADO`.
- **Phase 5 (US3 — T037..T049)**: Depende de Phase 2, de US1 (tópicos/metas) e de US2 (sessões projetadas para compor `todaySessions`/`overdueSessions`). *Nota*: o motor puro `ParetoKpiCalculator` (`T037`, `T040`) depende apenas de `T009` e pode ser implementado em paralelo com US1/US2.
- **Phase 6 (US4 — T050..T056)**: Depende de US3 (`StudyExecutionLogRepositoryPort`, `PlanKpiQueryService`, `TodayDashboardService` e `/`).
- **Phase 7 (US5 — T057..T066)**: Depende de US2 (`DefaultCyclicScheduleEngine`) e US4 (`SessionExecutionService`). *Nota*: os algoritmos puros das 3 estratégias (`T057`–`T059`, `T062`) dependem apenas de `T028` e podem rodar em paralelo com US3/US4.
- **Phase 8 (US6 — T067..T072)**: Depende de US1 (`/plans` + `LowRiskBlockSection`), US3 (`PlanKpiQueryService`) e US4 (`SessionExecutionService`).
- **Phase 9 (Polish — T073..T075)**: Depende da conclusão de todas as User Stories desejadas.

### Dependency Graph (User Stories)

```mermaid
flowchart LR
    P1[Phase 1: Setup] --> P2[Phase 2: Foundational]
    P2 --> US1[Phase 3: US1 Planos & Pareto 80/20 - P1]
    US1 --> US2[Phase 4: US2 Múltiplos Cronogramas & Calendário - P1]
    US2 --> US3[Phase 5: US3 Tela do Dia & KPIs - P1]
    US3 --> US4[Phase 6: US4 Check-in Diário Imutável - P1]
    US4 --> US5[Phase 7: US5 Dia Não Concluído 3 Estratégias - P2]
    US4 --> US6[Phase 8: US6 Baixo Risco Pontual & Histórico - P3]
    US5 --> Polish[Phase 9: Polish & Validação E2E]
    US6 --> Polish
```

### Parallel Opportunities

- **Phase 1**: `T002` (Maven/Spring Boot), `T003` (Next.js/Tailwind) e `T004` (Design System/PWA) rodam em paralelo após `T001`.
- **Phase 2**: `T008`+`T009` (Domínio puro Java 25), `T010` (Config/ProblemDetail), `T012` (API Client TS) e `T013` (Shell Mobile-First) rodam em paralelo com `T005`→`T006`→`T007` (Migrações Flyway).
- **Domínio puro antecipável em paralelo**:
  - `T037` + `T040` (`ParetoKpiCalculator` puro) podem rodar em paralelo com US1/US2 assim que `T009` concluir.
  - `T057` + `T058` + `T059` + `T062` (3 estratégias puras no `DefaultCyclicScheduleEngine`) podem rodar em paralelo com US3/US4 assim que `T028` concluir.
- **Dentro de cada User Story**: Testes (`[P]`), DTOs REST (`[P]`), clientes de API/Zod front-end (`[P]`) e componentes de UI (`[P]`) podem ser executados em paralelo enquanto o serviço de aplicação/persistência é implementado.

---

## Parallel Example: User Story 1 & User Story 5

```bash
# User Story 1 — Onda paralela após T013:
# Dev Back-end A: T016 (StudyPlanDraft + PlanIngestionService) + T017 (Ports)
# Dev Back-end B: T014 (PlanOriginDecouplingContractTest) + T020 (DTOs REST)
# Dev Front-end:  T022 (api/plans.ts + Zod) + T023 (PrincipalBlockSection, LowRiskBlockSection, Dialogs)

# User Story 5 — Onda paralela de testes determinísticos após T028:
# Paralelo 1: T057 (PushQueueStrategyTest)
# Paralelo 2: T058 (ReabsorbCircularStrategyTest)
# Paralelo 3: T059 (KeepAsIsStrategyTest)
# Paralelo 4: T061 (MissedSessionModal.test.tsx)
```

---

## Implementation Strategy

### MVP Incremento 1 (Vertical Slice P1 — Core Operacional Diário)

1. Concluir **Phase 1 (Setup)** + **Phase 2 (Foundational)** → Infraestrutura, PostgreSQL/Flyway com imutabilidade e domínio puro validados.
2. Concluir **Phase 3 (US1)** → Cadastro manual Pareto 80/20 sobre contrato desacoplado (`PlanIngestionService`).
3. Concluir **Phase 4 (US2)** → Múltiplos cronogramas cíclicos projetados como eventos datados no calendário.
4. Concluir **Phase 5 (US3)** + **Phase 6 (US4)** → Tela do Dia mobile-first, 4 KPIs determinísticos e check-in rápido imutável (`SC-001`, `SC-002`, `SC-003`, `SC-005`, `SC-006`).
5. **PARAR e VALIDAR**: Executar testes unitários, `PlanOriginDecouplingContractTest` e integração PostgreSQL antes de avançar.

### Incremental Delivery (Resiliência & Histórico Completo)

6. Adicionar **Phase 7 (US5 — P2)** → 3 estratégias determinísticas de dia não concluído (`SC-004`).
7. Adicionar **Phase 8 (US6 — P3)** → Consulta pontual de `BAIXO_RISCO` e tela `/history` filtrável.
8. Concluir **Phase 9 (Polish)** → Validação arquitetural, revisão visual mobile-first contra os protótipos `design/`, `docker compose up --build` e roteiro completo de `quickstart.md`.

---

## Notes

- Tarefas marcadas com `[P]` atuam em arquivos distintos sem bloqueio mútuo na mesma fase.
- Todos os campos restritos de `data-model.md` estão explicitamente citados nas tarefas de migração SQL (`T005`–`T007`), modelos de domínio (`T009`) e contrato de ingestão (`T016`), mantendo `data-model.md` como fonte canônica única de restrições.
- Em todas as entregas de código, manter zero dependências de framework em `backend/src/main/java/com/cursocron/domain/**` e zero edição manual de totais/KPIs.
- Manter escopo estrito de MVP (`FR-021`): não implementar chat de IA, raspagem de editais, autenticação multiusuário complexa ou sincronização offline bidirecional.
