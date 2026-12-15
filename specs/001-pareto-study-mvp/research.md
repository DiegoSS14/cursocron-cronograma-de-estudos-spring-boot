# Technical Research & Architectural Decisions: CursoCron MVP

**Feature Branch**: `001-pareto-study-mvp`
**Date**: 2026-12-15
**Related Spec**: [spec.md](./spec.md)
**Related Plan**: [plan.md](./plan.md)

## 1. Arquitetura Modular do Back-end (Java 25 + Spring Boot 3)

### Decision
Adotar arquitetura modular em camadas com fronteiras explícitas de domínio (Hexagonal / Clean Pragmática) em um único serviço Spring Boot 3.5+ (Java 25 LTS, Maven), organizado por contextos de domínio e separação rígida entre `domain` (Java puro, sem annotations de JPA ou Spring), `application` (casos de uso e portas), `infrastructure` (Spring Data JPA, Flyway, adaptadores) e `interfaces` (REST Controllers, DTOs com Bean Validation e ProblemDetail RFC 7807).

### Rationale
- **Testabilidade pura do núcleo determinístico**: o motor de cronograma cíclico (`CyclicScheduleEngine`), o reagendador das 3 estratégias (`MissedSessionRescheduler`) e o calculador de KPIs (`ParetoKpiCalculator`) ficam em `domain/service` usando apenas Java 25 (`java.time`, `BigDecimal`, `record`, sealed/enum types), permitindo centenas de testes unitários JUnit 5 em milissegundos sem subir Spring Context nem banco de dados.
- **Princípio I (Separação Origem vs. Execução)**: a porta de entrada única `PlanIngestionService` recebe um contrato estruturado `StudyPlanDraft` (contendo `PlanOrigin.MANUAL` no MVP e preparado para `PlanOrigin.AI_GENERATED` no futuro), valida as invariantes Pareto e persiste nas entidades canônicas. Os módulos de cronograma, check-in e KPIs dependem apenas das entidades persistidas (`StudyPlan`, `StudyTopic`, `CyclicSchedule`, `ScheduledSession`, `StudyExecutionLog`) — nunca do fluxo de criação manual.
- **YAGNI / Princípio V**: monolito modular em 1 projeto Spring Boot evita complexidade de microsserviços, mensageria ou múltiplos deploys desnecessários no MVP, mantendo fronteiras de pacote verificáveis (inclusive via testes de arquitetura / contrato).

### Alternatives Considered
- **Microsserviços separados (Planos vs. Cronograma vs. Métricas)**: rejeitado por violar o Princípio V (YAGNI) e introduzir consistência eventual onde o MVP exige cálculo transacional e determinístico em tempo real.
- **Active Record / lógica de negócio nos Controllers ou Entities JPA**: rejeitado por acoplar regras determinísticas de calendário e KPIs ao framework de persistência e dificultar a prova de determinismo e desacoplamento do contrato canônico.

---

## 2. Banco de Dados, Migrações e Imutabilidade Histórica (PostgreSQL + Flyway)

### Decision
Usar **PostgreSQL 16** com migrações versionadas via **Flyway** (`src/main/resources/db/migration/V1__*.sql`), chaves primárias `UUID` (geradas na aplicação para estabilidade de identificadores no domínio) e tabela append-only `study_execution_logs` para o histórico imutável. Para testes de integração, usar **Testcontainers (PostgreSQL 16)** como padrão principal (paridade real com DDL/constraints/triggers de PostgreSQL), com perfil opcional `test-h2` (modo PostgreSQL) caso Docker não esteja disponível em um ambiente restrito.

### Rationale
- **Paridade e integridade relacional**: `CHECK` constraints no banco garantem em última instância invariantes críticas (`meta_questoes >= 0`, `questions_done >= 0`, `questions_correct >= 0`, `questions_correct <= questions_done`, `planned_end_at > planned_start_at`, `actual_end_at > actual_start_at`).
- **Imutabilidade física do histórico (`Princípio III`)**: além de não expor endpoints nem métodos de `UPDATE`/`DELETE` para `StudyExecutionLog`, uma trigger de banco PostgreSQL (`prevent_execution_log_mutation`) bloqueia `UPDATE` e `DELETE` na tabela `study_execution_logs`, garantindo proteção em profundidade contra qualquer bug de aplicação.
- **Preservação de legibilidade histórica (`FR-005`, `FR-009`)**: `study_execution_logs` armazena tanto as chaves estrangeiras (`plan_id`, `topic_id`, `schedule_id`, `scheduled_session_id`) com `ON DELETE RESTRICT` quanto snapshots textuais (`topic_subject_snapshot`, `topic_title_snapshot`, `topic_block_snapshot`, `schedule_name_snapshot`), preservando histórico consultável mesmo após arquivamento ou renomeação de tópicos/cronogramas.
- **Testcontainers vs. H2**: triggers PL/pgSQL e tipos `TIMESTAMPTZ` / arrays / constraints se comportam de maneira 100% fiel no PostgreSQL via Testcontainers.

### Alternatives Considered
- **Apenas H2 em memória para testes**: rejeitado como estratégia única porque H2 não executa triggers PL/pgSQL idênticas ao PostgreSQL e mascara divergências de timezone/`TIMESTAMPTZ`.
- **Hibernate `ddl-auto=update`**: rejeitado por não prover migrações auditáveis nem controle versionado de schema (exigido `Flyway` com `ddl-auto=validate`).

---

## 3. Fuso Horário, Eventos com Período e Virada da Meia-Noite

### Decision
Persistir timestamps de eventos (`planned_start_at`, `planned_end_at`, `actual_start_at`, `actual_end_at`, `recorded_at`) como `TIMESTAMPTZ` (`OffsetDateTime` / `Instant` no Java, serializados em ISO-8601 com offset, ex.: `2026-12-15T19:00:00-03:00`). Persistir a configuração do cronograma com `timezone` IANA explícito (ex.: `America/Sao_Paulo`), `start_date` (`DATE`), `available_days_of_week`, `calendar_exceptions` (`DATE`) e janelas de horário `slot_windows` (`start_time TIME`, `end_time TIME`, `crosses_midnight BOOLEAN`).

### Rationale
- **Determinismo entre container UTC e dispositivo local**: o servidor Java em Docker normalmente roda em `UTC`, enquanto o candidato estuda no fuso local (ex.: `America/Sao_Paulo`). Guardar a `ZoneId` IANA no cronograma e aceitar `referenceDate` (`YYYY-MM-DD`) + `timezone` na consulta da Tela do Dia garante que "hoje", "em atraso" e "próximo dia disponível" sejam sempre consistentes com o relógio local do usuário (`Assumptions` em `spec.md`).
- **Eventos atravessando meia-noite**: se um slot padrão começa às `23:00` e termina às `00:30` (`crosses_midnight = true`, ou `end_time <= start_time` interpretado explicitamente como fim no dia `D+1`), o motor projeta `planned_start_at` em `D 23:00` e `planned_end_at` em `(D+1) 00:30`, satisfazendo sempre `planned_end_at > planned_start_at`.
- **Detecção de conflito de horário sem bloqueio**: ao consultar eventos do calendário ou da Tela do Dia (ou ao editar um evento específico), o back-end calcula sobreposições reais (`a.plannedStartAt < b.plannedEndAt && b.plannedStartAt < a.plannedEndAt`) entre sessões `PENDENTE` de todos os cronogramas ativos, retornando `hasTimeConflict: boolean` e `conflictingSessionIds: UUID[]` sem impedir nem apagar eventos (`FR-007`).

### Alternatives Considered
- **Armazenar apenas `LocalDate` sem horário**: rejeitado pois viola `FR-006`, `FR-007` e `FR-015` (eventos com data e hora de início e fim).
- **Usar `TIMESTAMP WITHOUT TIME ZONE`**: rejeitado por risco de ambiguidade entre containers Docker em UTC e navegadores em fusos distintos.

---

## 4. Algoritmo Determinístico do Motor de Cronograma Cíclico e 3 Estratégias

### Decision
Implementar `CyclicScheduleEngine` como serviço de domínio puro com estado explícito de projeção por cronograma:
- **Horizonte de projeção configurável**: padrão de `28 dias` corridos à frente (ou mínimo de `2 voltas completas` do ciclo, o que cobrir mais datas, limitado a um teto seguro ex. `90 dias`), renovado sob demanda (lazy/on-write) sempre que o ciclo gira, a agenda avança ou o usuário navega para meses futuros.
- **Elegibilidade de tópicos no ciclo (`FR-008`)**:
  - Os slots configurados no cronograma referenciam tópicos em ordem (`slotOrder`).
  - Ao projetar sessões futuras `PENDENTE`, o motor filtra automaticamente tópicos com `status == DOMINADO` ou `archived == true` (mantendo o slot salvo na configuração do ciclo para reativação automática caso o tópico volte para `EM_ANDAMENTO` ou `NAO_INICIADO`).
  - Tópicos `BAIXO_RISCO` nunca entram automaticamente na criação padrão do ciclo; só participam se o usuário incluí-los explicitamente na lista de slots do cronograma.
- **Ancoragem do ciclo e preservação histórica (`FR-009`)**:
  - Cada sessão projetada armazena `cycleRound` (inteiro `>= 1`), `cyclePosition` (posição no ciclo) e `isReabsorbed` (booleano).
  - Ao recalcular um cronograma após edição de slots/dias/horários, todas as sessões com status `CONCLUIDO` ou `NAO_CONCLUIDO` são **intocáveis**; apenas sessões `PENDENTE` futuras daquele cronograma são substituídas pela nova projeção determinística a partir do próximo slot livre.
- **Regras puras das 3 estratégias de `NAO_CONCLUIDO` (`FR-017`, `FR-018`)**:
  1. **`PUSH_QUEUE` (Empurrar fila +1 dia)**:
     - Marca a sessão alvo `S` como `NAO_CONCLUIDO` e grava `StudyExecutionLog` imutável (`outcome = NAO_CONCLUIDO`, `rescheduleStrategy = PUSH_QUEUE`).
     - Coleta a fila ordenada de sessões `PENDENTE` do mesmo cronograma com `plannedStartAt > S.plannedStartAt` (ou pendentes na data/após a âncora `max(S.scheduledDate, referenceDate)`).
     - Gera a sequência determinística de próximos `(LocalDate, SlotWindow)` disponíveis estritamente após `S` (respeitando `availableDaysOfWeek`, `calendarExceptions` e pulando qualquer slot já ocupado por sessão `CONCLUIDO`/`NAO_CONCLUIDO`, e nunca criando sessão pendente em data anterior a `referenceDate`).
     - Insere o tópico de `S` na cabeça dessa fila futura e realoca todos os itens subsequentes `+1` posição à frente na linha de slots disponíveis (efeito cascata exclusivo daquele cronograma).
  2. **`REABSORB_CIRCULAR` (Reabsorver no ciclo — Fila Circular)**:
     - Marca a sessão alvo `S` como `NAO_CONCLUIDO` e grava `StudyExecutionLog` imutável (`outcome = NAO_CONCLUIDO`, `rescheduleStrategy = REABSORB_CIRCULAR`).
     - Preserva 100% intactas as datas e horários de todas as sessões `PENDENTE` já alocadas na volta atual (`cycleRound == S.cycleRound`).
     - Procura o primeiro slot livre (disponível e não ocupado por nenhuma sessão) entre `max(S.plannedStartAt, referenceDate)` e o término da volta atual `S.cycleRound`.
     - Se existir um slot livre intermediário, aloca ali a sessão reabsorvida (`isReabsorbed = true`, `cycleRound = S.cycleRound`). Caso não exista slot livre no meio da volta, insere o tópico ao final da volta atual `S.cycleRound` (mantendo ordem FIFO via `reabsorbedOrder` se múltiplos tópicos forem reabsorvidos) e reprojeta apenas as voltas futuras subsequentes (`cycleRound > S.cycleRound`) a partir do slot seguinte, mantendo intacta toda a volta atual sem efeito dominó.
  3. **`KEEP_AS_IS` (Manter como está)**:
     - Marca a sessão alvo `S` como `NAO_CONCLUIDO` e grava `StudyExecutionLog` imutável (`outcome = NAO_CONCLUIDO`, `rescheduleStrategy = KEEP_AS_IS`).
     - Não altera nenhuma sessão futura `PENDENTE` do cronograma.

### Rationale
- Cumpre literalmente `FR-008`, `FR-009`, `FR-017`, `FR-018` e `SC-004`, inclusive cenários complexos: dias de folga no meio do push, múltiplos tópicos no mesmo dia, reabsorção de 2+ tópicos preservando ordem relativa, e pendências retroativas sem criar sessões no passado.
- 100% determinístico: dada a entrada `(scheduleConfig, existingSessions, targetSessionId, strategy, referenceDate)`, a saída é uma função pura.

### Alternatives Considered
- **Projeção puramente virtual sem persistir sessões futuras `PENDENTE`**: rejeitada porque `FR-007` exige edição individual do período (`início` e `fim`) de uma sessão específica no calendário, além de rastrear individualmente pendências de dias anteriores (`FR-019`) e desfechos por evento (`FR-017`).

---

## 5. Cálculo Determinístico de KPIs e Agregação em Back-end

### Decision
Não armazenar colunas mutáveis de `totalQuestoesRealizadas` ou `totalAcertos` na tabela `study_topics` nem na tabela `study_plans`. Derivar 100% dos contadores por tópico e dos 4 KPIs globais no back-end via agregação SQL (`SUM(questions_done)`, `SUM(questions_correct)`) sobre `study_execution_logs` (filtrados por `outcome = 'CONCLUIDO'`) combinada com `meta_questoes` dos tópicos ativos do escopo (`PRINCIPAL` por padrão ou `CONSOLIDADO`), processada no serviço puro `ParetoKpiCalculator`.

### Rationale
- **Fonte única de verdade (`Princípio IV`, `FR-010`..`FR-013`)**: elimina fisicamente a possibilidade de dessincronização entre histórico, contadores de tópico e KPIs do topo.
- **Performance no MVP**: para um usuário individual (centenas a poucos milhares de registros de execução), uma consulta agregada indexada (`INDEX idx_exec_log_plan_topic_outcome ON study_execution_logs(plan_id, topic_id, outcome)`) executa em `< 5 ms` no PostgreSQL.
- **Regras exatas de cálculo**:
  - Escopo `PRINCIPAL`: considera tópicos não arquivados do plano com `block = PRINCIPAL` (e para o modo `CONSOLIDADO`: `PRINCIPAL` + `BAIXO_RISCO`). Observação: se um tópico foi arquivado mas já teve execuções históricas, definimos de forma explícita e consistente se entra nos KPIs: tópicos arquivados permanecem no histórico (`FR-005`), e seus registros realizados podem ser mantidos ou filtrados — para consistência estrita com `FR-005` ("mantendo todos os registros históricos já executados preservados e contabilizados") e `FR-010` ("soma das metas dos tópicos do escopo ativo"), incluímos na soma de `metaTotalQuestoes` os tópicos ativos do escopo e nas métricas reais os tópicos com registros no escopo, ou melhor: incluir todos os tópicos do bloco do plano que estão ativos + contribuições históricas preservadas, garantindo que arquivar um tópico nunca faça desaparecer questões que o candidato realmente resolveu! Mais precisamente:
    - Tópico arquivado tem `metaEfetiva = 0` na meta futura se arquivado? Melhor ainda: para manter a fórmula `FR-011` (`soma(min(realizadas_i, meta_i)) / soma(meta_i)`) 100% consistente entre detalhe e topo (`SC-003`), um tópico arquivado mantém sua `meta_questoes` original preservada no histórico ou é contabilizado no bloco original (e exibido em seção "Arquivados" se consultado), garantindo que `Questões Realizadas` e `Média de Acertos` nunca percam histórico. Documentaremos a regra exata no `data-model.md`!
  - `progressoGeralPercent`:
    - Se `metaTotalQuestoes == 0`: retorna `0.0` (sem `NaN` ou infinito).
    - Caso contrário: `BigDecimal` com `SUM(min(realizadas_i, meta_i)) * 100 / metaTotalQuestoes`, arredondado com `scale = 1, RoundingMode.HALF_UP`.
  - `mediaAcertosPercent`:
    - Se `questoesRealizadas == 0`: retorna `0.0` (com flag `hasAnsweredQuestions: false` para a UI poder exibir `0%` ou `—` se desejar, mantendo o valor numérico seguro `0.0`).
    - Caso contrário: `BigDecimal` com `SUM(acertos_i) * 100 / questoesRealizadas`, arredondado com `scale = 1, RoundingMode.HALF_UP`.

### Alternatives Considered
- **Contadores desnormalizados atualizados em cada check-in**: rejeitado por violar o espírito do Princípio IV (risco de divergência e manutenção de totais paralelos).
- **Cálculo de KPIs no front-end**: rejeitado pois a decisão arquitetural obrigatória exige cálculo determinístico no back-end a partir dos registros reais de estudo.

---

## 6. Front-end Next.js (App Router) + TypeScript + Tailwind CSS + PWA Básico

### Decision
Usar **Next.js 15 (App Router)** com **TypeScript strict**, **Tailwind CSS v4** (ou v3.4 estável com tokens semânticos claros para contraste Pareto 80/20), **TanStack Query (React Query)** ou fetch client tipado + revalidação para estado assíncrono e **Zod** para validação instantânea no formulário mobile (espelhando as validações do Bean Validation do back-end). Configurar PWA básico nativo do Next.js App Router (`app/manifest.ts` gerando `/manifest.webmanifest`, ícones SVG/PNG em `public/icons/`, viewport/theme-color metadata e service worker mínimo opcional apenas para instalabilidade, sem offline-write sync complexo).

### Rationale
- **Mobile-first rápido (`SC-002`)**: navegação inferior fixa (`BottomNav`) no celular com 4 destinos diretos (`Hoje`, `Calendário`, `Plano`, `Histórico`) e sidebar compacta em desktop (`md:`/`lg:`). Na Tela do Dia (`/`), os 4 KPIs ficam em grade `2×2` compacta no topo (com pill explícita `Bloco Principal (80/20)` / toggle `Consolidado`), e o card da sessão de hoje traz botão primário de check-in abrindo um bottom-sheet mobile pré-preenchido com `início`/`fim` do evento, permitindo concluir em ≤ 3 toques e < 20s.
- **Hierarquia Visual Pareto 80/20 (`Princípio II`)**:
  - `PRINCIPAL`: cards de alto contraste com badges de prioridade (`ALTA` destaque forte, `MEDIA`, `BAIXA`), barra de progresso da meta e ação recomendada em evidência.
  - `BAIXO_RISCO`: seção claramente separada abaixo, com cabeçalho explícito `"Baixo Risco / Consulta Pontual"`, visual discreto/neutro (muted surface) e ação rápida `"Registrar Consulta Pontual"`.
- **PWA básico pragmático (`Princípio V`)**: `manifest.ts` nativo do Next.js + ícones + `apple-web-app` meta tags permite adicionar o CursoCron à tela inicial do Android/iOS como app standalone sem introduzir bugs de cache offline/conflito de sincronização fora do escopo do MVP.

### Alternatives Considered
- **PWA offline-first com IndexedDB + sync bidirecional**: rejeitado por violar YAGNI (`Princípio V`) e conflitar com a fonte única de verdade determinística no back-end PostgreSQL.
- **SPA pura (Vite + React)**: rejeitado porque a stack definida pelo usuário especifica Next.js (App Router) + TypeScript + Tailwind CSS.

---

## 7. Execução Local e Orquestração (Docker + Docker Compose)

### Decision
Fornecer `docker-compose.yml` na raiz do repositório orquestrando 3 serviços com healthchecks e rede interna isolada:
1. `postgres` (`postgres:16-alpine`) com volume persistente `cursocron_pgdata` e healthcheck `pg_isready`.
2. `backend` (multi-stage build `maven:3.9-eclipse-temurin-25` -> `eclipse-temurin:25-jre-alpine`, porta `8080`, rodando Flyway automaticamente no startup e expondo `/actuator/health`).
3. `frontend` (multi-stage build `node:22-alpine`, Next.js `output: 'standalone'`, porta `3000`, consumindo a API via `NEXT_PUBLIC_API_BASE_URL` / proxy BFF interno).

### Rationale
- Garante ambiente 100% reproduzível com um único comando `docker compose up --build`, atendendo ao requisito de execução local e deploy reproduzível sem exigir instalação manual de PostgreSQL ou configuração complexa.
- O proxy/rewrites do Next.js (`/api/v1/*` -> `http://backend:8080/api/v1/*` no Docker ou `http://localhost:8080/api/v1/*` em dev local) elimina problemas de CORS em diferentes dispositivos móveis na rede local (ex.: testar no smartphone apontando para o IP local da máquina).

### Alternatives Considered
- **Subir apenas o Postgres no Docker e exigir Java + Node locais**: mantido como fluxo secundário de desenvolvimento rápido (`docker compose up postgres` + `mvn spring-boot:run` + `npm run dev`), enquanto `docker compose up --build` sobe a stack completa.

