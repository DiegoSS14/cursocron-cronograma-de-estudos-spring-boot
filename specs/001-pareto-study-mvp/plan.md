# Implementation Plan: MVP de Planejamento e Acompanhamento de Estudos Pareto 80/20 (CursoCron)

**Branch**: `001-pareto-study-mvp` | **Date**: 2026-12-15 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `specs/001-pareto-study-mvp/spec.md`

## Summary

O MVP do **CursoCron** entrega uma aplicação web responsiva **mobile-first** (com suporte a PWA básico) para candidatos a concursos públicos planejarem e executarem estudos guiados pela metodologia **Pareto 80/20**, com separação estrita entre **Bloco Principal** e **Bloco Baixo Risco / Consulta Pontual**, suporte a **múltiplos cronogramas cíclicos** projetados como eventos datados com hora de início e fim, **check-in diário** em histórico imutável append-only, **3 estratégias determinísticas** para dias não concluídos (`Empurrar fila +1 dia`, `Reabsorver no ciclo / Fila Circular`, `Manter como está`) e **4 KPIs globais determinísticos**.

A solução técnica utiliza um monorepo simples com **back-end modular em Java 25 + Spring Boot 3** (separação explícita entre `domain`, `application`, `infrastructure` e `interfaces`), **PostgreSQL 16** com migrações versionadas via **Flyway** e proteção de imutabilidade no banco, **front-end Next.js (App Router) + TypeScript + Tailwind CSS** e orquestração reproduzível via **Docker + Docker Compose**. Toda ingestão de planos é isolada atrás da porta única `PlanIngestionService` / contrato `StudyPlanDraft` (`MANUAL` no MVP; preparado para `AI_GENERATED` no futuro), mantendo o motor de ciclos, o check-in e os KPIs 100% agnósticos à origem do cadastro.

## Technical Context

**Language/Version**: Back-end: Java 25 (LTS); Front-end: TypeScript 5.x (strict) sobre Node.js 22 (LTS)

**Primary Dependencies**:
- Back-end: Spring Boot 3.5+ (Spring Web, Spring Data JPA, Bean Validation, Spring Boot Actuator), Flyway Core + PostgreSQL, Maven 3.9+
- Front-end: Next.js 15 (App Router), React 19, Tailwind CSS, Zod (validação client-side espelhando Bean Validation), Lucide React (ícones leves), manifest PWA nativo (`app/manifest.ts`)
- Infraestrutura local/deploy: Docker & Docker Compose (`postgres:16-alpine`, multi-stage `backend` e `frontend`)

**Storage**: PostgreSQL 16 com migrações versionadas via Flyway (`spring.jpa.hibernate.ddl-auto=validate`), tabela append-only `study_execution_logs` protegida por trigger PostgreSQL contra `UPDATE`/`DELETE` e `CHECK` constraints de integridade.

**Testing**:
- Back-end Unitário (Domínio puro): JUnit 5 + AssertJ (cobertura exaustiva de `CyclicScheduleEngine`, 3 estratégias, `ParetoKpiCalculator`, casos de borda e virada de meia-noite)
- Back-end Contrato (`SC-006`): testes de contrato validando `PlanIngestionService` com `PlanOrigin.AI_GENERATED` percorrendo ciclo, check-in e KPIs sem passar pela API manual
- Back-end Integração: `@SpringBootTest` + MockMvc + **Testcontainers (PostgreSQL 16)** (com perfil alternativo `test-h2` em modo PostgreSQL se Docker não estiver presente)
- Front-end: Vitest + React Testing Library (componentes críticos mobile-first e estados KPI) e verificação responsiva em viewports mobile (`375×812`) e desktop (`1280×800`)

**Target Platform**: Aplicação Web Responsiva Mobile-First (smartphones iOS/Android via navegador ou PWA instalado na tela inicial + navegadores desktop modernos) com back-end Linux containerizado.

**Project Type**: Web application full-stack (`backend/` API REST Spring Boot + `frontend/` Next.js App Router + `docker-compose.yml`).

**Performance Goals**:
- Resposta das rotas críticas (`GET /api/v1/today`, `POST /api/v1/sessions/{id}/complete`, `POST /api/v1/sessions/{id}/miss`, `GET /api/v1/plans/{id}/kpis`): `< 150 ms` p95 em ambiente local/single-user
- Fluxo mobile de check-in diário (`SC-002`): concluível em `<= 3` interações principais e `< 20` segundos
- Testes unitários de domínio puro: execução em `< 2 s`

**Constraints**:
- Imutabilidade histórica estrita (`study_execution_logs` append-only em aplicação e banco)
- Cálculo 100% determinístico de KPIs e reagendamentos no back-end (zero `NaN`, zero divisão por zero, proibição de edição manual de totais)
- Respeito ao fuso horário local do usuário (`TIMESTAMPTZ` + `ZoneId` IANA no cronograma + `referenceDate` na Tela do Dia)
- Escopo estrito de MVP: sem IA, sem raspagem/busca de editais, sem multiusuário complexo, sem sync offline complexo

**Scale/Scope**: Uso individual por instância (1 candidato, múltiplos planos, múltiplos cronogramas ativos simultâneos, centenas de tópicos e milhares de registros históricos), 4 telas principais mobile-first (`Hoje`, `Calendário`, `Plano`, `Histórico`) + fluxos modais/bottom-sheet de check-in e reagendamento.

## Constitution Check

*GATE: Evaluated before Phase 0 research and re-evaluated after Phase 1 design.*

| Princípio / Portão | Verificação Pré-Pesquisa | Verificação Pós-Design (Phase 1) | Evidência nos Artefatos |
|---|---|---|---|
| **I. Separação Origem vs. Execução** | PASS | PASS | `PlanIngestionService` + `StudyPlanDraft` com `PlanOrigin (MANUAL \| AI_GENERATED)` isolados em `domain/ingestion`; `domain/schedule`, `domain/execution` e `domain/kpi` não referenciam `PlanOrigin` nem DTOs manuais ([domain-ports.md](./contracts/domain-ports.md)). |
| **II. Hierarquia Pareto 80/20** | PASS | PASS | `ParetoBlock (PRINCIPAL \| BAIXO_RISCO)` obrigatório em `study_topics`; API retorna `principalTopics` e `lowRiskTopics` separados em `StudyPlanDetailResponse`; `ParetoKpiCalculator` filtra por `KpiScope.PRINCIPAL` por padrão ([data-model.md](./data-model.md), [openapi.yaml](./contracts/openapi.yaml)). |
| **III. Integridade do Cronograma e Imutabilidade Histórica** | PASS | PASS | `CyclicScheduleEngine` implementa regras puras determinísticas para `PUSH_QUEUE`, `REABSORB_CIRCULAR` e `KEEP_AS_IS` operando somente sobre `PENDENTE` futuro do cronograma alvo; `study_execution_logs` é append-only com trigger PostgreSQL bloqueando `UPDATE`/`DELETE` e `ON DELETE RESTRICT` para proteção de histórico ([data-model.md](./data-model.md)). |
| **IV. Consistência Determinística de Métricas e KPIs** | PASS | PASS | Zero colunas mutáveis de totais em `study_plans` e `study_topics`; cálculo exclusivo no back-end (`ParetoKpiCalculator`) a partir de `study_execution_logs` com teto `min(feitas_i, meta_i)` em `Progresso Geral (%)` e proteção contra divisão por zero (`0.0`). |
| **V. Escopo Estrito de MVP e Mobile-First** | PASS | PASS | Nenhuma funcionalidade de IA, busca de editais ou autenticação multiusuário incluída; Next.js App Router mobile-first com navegação inferior, bottom-sheet de check-in em ≤ 3 toques e PWA básico (`manifest.ts`) sem offline sync especulativo. |
| **Portões de Qualidade (Testes & Mobile-First)** | PASS | PASS | Estratégia explícita de testes unitários determinísticos de domínio, teste de contrato `AI_GENERATED` (`SC-006`), integração com Testcontainers e roteiro de validação mobile-first em [quickstart.md](./quickstart.md). |

**Gate Result**: **APPROVED** — Zero violações constitucionais.

## Decisões Arquiteturais Obrigatórias (Mapeamento Técnico)

1. **Desacoplamento da Origem do Plano (`PlanIngestionService` / `StudyPlanDraft`)**:
   - Toda criação de plano entra pela porta `com.cursocron.domain.ingestion.PlanIngestionService#ingest(StudyPlanDraft)`.
   - `StudyPlanDraft` carrega `title`, `targetExam`, `origin` (`MANUAL` ou `AI_GENERATED`) e lista opcional de `StudyTopicDraft` aderente ao contrato canônico.
   - No MVP, o adaptador REST (`PlanController`) instancia `StudyPlanDraft` sempre com `PlanOrigin.MANUAL`. Futuramente, um adaptador de IA preencherá o mesmo `StudyPlanDraft` com `PlanOrigin.AI_GENERATED` sem alterar uma única linha de `CyclicScheduleEngine`, `SessionExecutionService`, `ParetoKpiCalculator` ou `TodayDashboardService`.

2. **Motor Determinístico de Cronograma Cíclico e 3 Estratégias (`CyclicScheduleEngine`)**:
   - Implementado em Java 25 puro (`com.cursocron.domain.schedule`), sem acoplamento a Spring/JPA.
   - Suporta múltiplos cronogramas simultâneos (`cyclic_schedules`) no mesmo plano ou em planos distintos, cada um com seus dias disponíveis, exceções de calendário, `slots_per_day`, janelas de horário (`startTime`, `endTime`, suporte a virada de meia-noite) e `timezone` IANA.
   - Aplica deterministicamente `FR-008` (exclui `DOMINADO` e arquivados das projeções futuras; `BAIXO_RISCO` fora do ciclo automático por padrão) e `FR-009` (reprojeções alteram apenas `PENDENTE` futuro do cronograma editado).
   - Implementa `PUSH_QUEUE`, `REABSORB_CIRCULAR` e `KEEP_AS_IS` preservando 100% das sessões encerradas (`CONCLUIDO` / `NAO_CONCLUIDO`) e gravando log imutável append-only com snapshots textuais.
   - Detecta conflitos de horário (`hasTimeConflict`, `conflictingSessionIds`) entre eventos ativos para destaque visual sem impedir ou sobrescrever sessões.

3. **Cálculo Determinístico de KPIs e Hierarquia Pareto 80/20 (`ParetoKpiCalculator`)**:
   - Executado exclusivamente no back-end a partir da agregação dos registros reais `CONCLUIDO` em `study_execution_logs` cruzados com `study_topics.question_goal`.
   - Recorte padrão obrigatório: `KpiScope.PRINCIPAL`; alternância explícita sob demanda para `KpiScope.CONSOLIDADO` (`PRINCIPAL` + `BAIXO_RISCO`).
   - Fórmulas exatas com `BigDecimal` (`scale = 1`, `RoundingMode.HALF_UP`) e proteção determinística para `Meta Total = 0` e `Questões Realizadas = 0` (sem `NaN` ou erro de divisão por zero).

## Project Structure

### Documentation (this feature)

```text
specs/001-pareto-study-mvp/
├── plan.md                  # Este documento (plano técnico e arquitetural)
├── research.md              # Decisões técnicas e alternativas avaliadas (Phase 0)
├── data-model.md            # Modelo ER, schema PostgreSQL/Flyway, enums e invariantes (Phase 1)
├── quickstart.md            # Guia de execução Docker/local e cenários de validação E2E (Phase 1)
├── contracts/
│   ├── openapi.yaml         # Contrato completo da API REST OpenAPI 3.1 (Phase 1)
│   └── domain-ports.md      # Contratos das portas de domínio Java 25 (Phase 1)
├── checklists/
│   └── requirements.md      # Checklist de qualidade da especificação
└── tasks.md                 # Gerado posteriormente pelo comando /speckit-tasks
```

### Source Code (repository root)

```text
cursocron/
├── docker-compose.yml                         # Orquestração PostgreSQL 16 + backend + frontend
├── .env.example                               # Variáveis de ambiente documentadas
├── README.md                                  # Visão geral e atalhos de execução
│
├── backend/                                   # Java 25 + Spring Boot 3 (Maven)
│   ├── Dockerfile                             # Multi-stage build (Maven -> JRE 25 Alpine)
│   ├── pom.xml                                # Spring Web, Data JPA, Validation, Flyway, Postgres, Testcontainers
│   └── src/
│       ├── main/
│       │   ├── java/com/cursocron/
│       │   │   ├── CursoCronApplication.java
│       │   │   ├── domain/                    # JAVA PURO (zero imports de Spring ou JPA)
│       │   │   │   ├── model/                 # Enums e agregados/entidades de domínio
│       │   │   │   │   ├── PlanStatus.java
│       │   │   │   │   ├── PlanOrigin.java
│       │   │   │   │   ├── ParetoBlock.java
│       │   │   │   │   ├── TopicPriority.java
│       │   │   │   │   ├── TopicStatus.java
│       │   │   │   │   ├── ScheduleStatus.java
│       │   │   │   │   ├── CalendarExceptionType.java
│       │   │   │   │   ├── SessionStatus.java
│       │   │   │   │   ├── ExecutionSource.java
│       │   │   │   │   ├── ExecutionOutcome.java
│       │   │   │   │   ├── RescheduleStrategy.java
│       │   │   │   │   ├── KpiScope.java
│       │   │   │   │   ├── StudyPlan.java
│       │   │   │   │   ├── StudyTopic.java
│       │   │   │   │   ├── CyclicSchedule.java
│       │   │   │   │   ├── ScheduleSlotWindow.java
│       │   │   │   │   ├── ScheduleCalendarException.java
│       │   │   │   │   ├── ScheduledSession.java
│       │   │   │   │   └── StudyExecutionLog.java
│       │   │   │   ├── ingestion/             # Fronteira única de entrada de planos (Princípio I)
│       │   │   │   │   ├── StudyPlanDraft.java
│       │   │   │   │   ├── StudyTopicDraft.java
│       │   │   │   │   └── PlanIngestionService.java
│       │   │   │   ├── schedule/              # Motor determinístico de ciclo e 3 estratégias (Princípio III)
│       │   │   │   │   ├── CyclicScheduleEngine.java
│       │   │   │   │   ├── DefaultCyclicScheduleEngine.java
│       │   │   │   │   ├── AvailableSlotTimeline.java
│       │   │   │   │   └── RescheduleOutcome.java
│       │   │   │   ├── kpi/                   # Cálculo determinístico Pareto 80/20 (Princípios II e IV)
│       │   │   │   │   ├── ParetoKpiCalculator.java
│       │   │   │   │   ├── DefaultParetoKpiCalculator.java
│       │   │   │   │   ├── TopicMetricsInput.java
│       │   │   │   │   └── ParetoKpiSnapshot.java
│       │   │   │   └── exception/             # Exceções semânticas de domínio
│       │   │   │       ├── DomainValidationException.java
│       │   │   │       ├── ResourceNotFoundException.java
│       │   │   │       └── HistoricalDataProtectedException.java
│       │   │   ├── application/               # Casos de uso transacionais e portas de repositório
│       │   │   │   ├── port/                  # Interfaces de persistência (Repository Ports)
│       │   │   │   │   ├── StudyPlanRepositoryPort.java
│       │   │   │   │   ├── StudyTopicRepositoryPort.java
│       │   │   │   │   ├── CyclicScheduleRepositoryPort.java
│       │   │   │   │   ├── ScheduledSessionRepositoryPort.java
│       │   │   │   │   └── StudyExecutionLogRepositoryPort.java
│       │   │   │   └── usecase/               # Serviços de aplicação (@Transactional)
│       │   │   │       ├── DefaultPlanIngestionService.java
│       │   │   │       ├── StudyPlanManagementService.java
│       │   │   │       ├── StudyTopicManagementService.java
│       │   │   │       ├── CyclicScheduleManagementService.java
│       │   │   │       ├── SessionExecutionService.java
│       │   │   │       ├── PlanKpiQueryService.java
│       │   │   │       └── TodayDashboardService.java
│       │   │   ├── infrastructure/            # Adaptadores de persistência, JPA, Flyway e Config
│       │   │   │   ├── config/
│       │   │   │   │   ├── DomainBeanConfig.java
│       │   │   │   │   └── WebCorsConfig.java
│       │   │   │   └── persistence/
│       │   │   │       ├── entity/            # Entidades JPA (*JpaEntity)
│       │   │   │       ├── repository/        # Spring Data JPA Repositories + agregações SQL
│       │   │   │       ├── mapper/            # Mapeadores domínio <-> JPA
│       │   │   │       └── adapter/           # Implementações das Repository Ports
│       │   │   └── interfaces/                # Camada REST (Controllers, DTOs, ProblemDetail)
│       │   │       └── rest/
│       │   │           ├── PlanController.java
│       │   │           ├── TopicController.java
│       │   │           ├── ScheduleController.java
│       │   │           ├── SessionController.java
│       │   │           ├── TodayController.java
│       │   │           ├── HistoryController.java
│       │   │           ├── GlobalExceptionHandler.java
│       │   │           └── dto/               # Request/Response records com Bean Validation
│       │   └── resources/
│       │       ├── application.yml
│       │       ├── application-docker.yml
│       │       └── db/migration/
│       │           ├── V1__create_plans_and_topics.sql
│       │           ├── V2__create_schedules_and_sessions.sql
│       │           └── V3__create_immutable_execution_logs.sql
│       └── test/
│           ├── java/com/cursocron/
│           │   ├── domain/                    # Testes unitários puros (JUnit 5 + AssertJ)
│           │   │   ├── schedule/
│           │   │   │   ├── CyclicScheduleEngineTest.java
│           │   │   │   ├── PushQueueStrategyTest.java
│           │   │   │   ├── ReabsorbCircularStrategyTest.java
│           │   │   │   ├── KeepAsIsStrategyTest.java
│           │   │   │   └── TimeConflictDetectionTest.java
│           │   │   └── kpi/
│           │   │       └── ParetoKpiCalculatorTest.java
│           │   ├── contract/                  # Testes de contrato de desacoplamento (SC-006)
│           │   │   └── PlanOriginDecouplingContractTest.java
│           │   └── integration/               # Testes de integração (Testcontainers PostgreSQL)
│           │       ├── AbstractPostgresIntegrationTest.java
│           │       ├── PlanAndTopicFlowIntegrationTest.java
│           │       ├── MultipleSchedulesAndRescheduleIntegrationTest.java
│           │       ├── ImmutableExecutionLogDbTriggerTest.java
│           │       └── TodayDashboardAndKpisIntegrationTest.java
│           └── resources/
│               └── application-test.yml
│
└── frontend/                                  # Next.js 15 (App Router) + TypeScript + Tailwind CSS + PWA
    ├── Dockerfile                             # Multi-stage build (Node 22 -> standalone)
    ├── package.json
    ├── next.config.ts                         # output: 'standalone' + rewrites /api/v1 -> backend
    ├── tailwind.config.ts
    ├── tsconfig.json
    ├── public/
    │   └── icons/                             # Ícones PWA (192x192, 512x512, maskable)
    └── src/
        ├── app/
        │   ├── layout.tsx                     # Shell mobile-first (BottomNav mobile / Sidebar desktop) + viewport/PWA metadata
        │   ├── manifest.ts                    # PWA manifest nativo (/manifest.webmanifest)
        │   ├── globals.css                    # Tokens semânticos Pareto (destaque Principal vs discreto Baixo Risco)
        │   ├── page.tsx                       # Tela do Dia (4 KPIs + eventos de hoje + pendências + quick check-in)
        │   ├── plans/
        │   │   └── page.tsx                   # Gestão de Planos e Tópicos (separação Principal vs Baixo Risco)
        │   ├── calendar/
        │   │   └── page.tsx                   # Múltiplos Cronogramas Cíclicos + Calendário com eventos/horários
        │   └── history/
        │       └── page.tsx                   # Histórico imutável cronológico com filtros
        ├── components/
        │   ├── layout/
        │   │   ├── AppShell.tsx
        │   │   ├── BottomNav.tsx
        │   │   └── PlanFocusSelector.tsx
        │   ├── kpi/
        │   │   ├── KpiHeaderGrid.tsx          # 4 KPIs em grid 2x2 mobile / 4x1 desktop
        │   │   └── KpiScopeToggle.tsx         # Badge/toggle explícito PRINCIPAL (80/20) vs CONSOLIDADO
        │   ├── today/
        │   │   ├── SessionEventCard.tsx       # Card com horário, conflito visual, ação recomendada, histórico recente
        │   │   ├── OverdueSessionsBanner.tsx  # Pendências de datas anteriores (FR-019)
        │   │   ├── CheckInBottomSheet.tsx     # Check-in rápido pré-preenchido (≤ 3 toques / < 20s)
        │   │   └── MissedSessionModal.tsx     # Escolha explícita das 3 estratégias com explicação
        │   ├── plans/
        │   │   ├── PrincipalBlockSection.tsx  # Destaque primário Pareto 80/20
        │   │   ├── LowRiskBlockSection.tsx    # Seção discreta "Baixo Risco / Consulta Pontual"
        │   │   ├── PlanFormDialog.tsx
        │   │   ├── TopicFormDialog.tsx
        │   │   └── PunctualStudySheet.tsx     # Registro pontual avulso em Baixo Risco
        │   └── calendar/
        │       ├── ScheduleManagerPanel.tsx   # Criar/editar/pausar/arquivar múltiplos cronogramas
        │       ├── CalendarAgendaView.tsx     # Visão diária/semanal/mensal mobile-first com alerta de sobreposição
        │       └── EditSessionPeriodDialog.tsx
        ├── lib/
        │   ├── api/                           # Cliente HTTP tipado aderente a contracts/openapi.yaml
        │   │   ├── client.ts
        │   │   ├── types.ts
        │   │   ├── plans.ts
        │   │   ├── schedules.ts
        │   │   ├── sessions.ts
        │   │   └── today.ts
        │   ├── validation/                    # Schemas Zod espelhando Bean Validation
        │   └── date/                          # Utilitários de fuso horário local e formatação de períodos
        └── tests/                             # Testes Vitest + React Testing Library
            ├── KpiHeaderGrid.test.tsx
            ├── CheckInBottomSheet.test.tsx
            └── MissedSessionModal.test.tsx
```

**Structure Decision**: Adotou-se uma estrutura de aplicação web full-stack com dois diretórios raiz claros (`backend/` e `frontend/`) coordenados por `docker-compose.yml` na raiz. No `backend/`, a separação em pacotes `domain`, `application`, `infrastructure` e `interfaces` garante que todas as regras puras (ingestão canônica `StudyPlanDraft`, motor cíclico, 3 estratégias e cálculo de KPIs) permaneçam isoladas de frameworks e testáveis em milissegundos, mantendo a simplicidade de um único artefato Spring Boot (YAGNI). No `frontend/`, o Next.js App Router organiza as 4 rotas operacionais (`Hoje`, `Planos`, `Calendário`, `Histórico`) com proxy `/api/v1/*` transparente para o back-end.

## Complexity Tracking

> Nenhuma violação da Constituição foi identificada nos portões Pré-Pesquisa ou Pós-Design. Esta tabela permanece vazia intencionalmente.

| Violation | Why Needed | Simpler Alternative Rejected Because |
|-----------|------------|-------------------------------------|
| *Nenhuma* | — | — |
