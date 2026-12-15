# Data Model & Domain Specification: CursoCron MVP

**Feature Branch**: `001-pareto-study-mvp`
**Date**: 2026-12-15
**Related Spec**: [spec.md](./spec.md)
**Related Plan**: [plan.md](./plan.md)

## 1. Visão Geral e Diagrama Entidade-Relacionamento

O modelo de dados separa estritamente a **estrutura canônica do plano** (`study_plans`, `study_topics`), a **configuração dos cronogramas cíclicos** (`cyclic_schedules`, `schedule_cycle_slots`, `schedule_slot_windows`, `schedule_calendar_exceptions`), a **projeção de eventos no calendário** (`scheduled_sessions`) e o **log imutável de execuções** (`study_execution_logs`).

Nenhum total agregado (`questoes_realizadas`, `acertos`, `progresso_geral`, `media_acertos`) é persistido como coluna mutável; todos os KPIs e acumulados por tópico são derivados deterministicamente de `study_execution_logs` + `study_topics.question_goal`.

```mermaid
erDiagram
    STUDY_PLANS ||--o{ STUDY_TOPICS : "contem"
    STUDY_PLANS ||--o{ CYCLIC_SCHEDULES : "possui"
    STUDY_PLANS ||--o{ SCHEDULED_SESSIONS : "agrupa"
    STUDY_PLANS ||--o{ STUDY_EXECUTION_LOGS : "registra"

    CYCLIC_SCHEDULES ||--o{ SCHEDULE_CYCLE_SLOTS : "define_ordem"
    CYCLIC_SCHEDULES ||--o{ SCHEDULE_SLOT_WINDOWS : "define_horarios"
    CYCLIC_SCHEDULES ||--o{ SCHEDULE_CALENDAR_EXCEPTIONS : "define_excecoes"
    CYCLIC_SCHEDULES ||--o{ SCHEDULED_SESSIONS : "projeta"
    CYCLIC_SCHEDULES |o--o{ STUDY_EXECUTION_LOGS : "origina"

    STUDY_TOPICS ||--o{ SCHEDULE_CYCLE_SLOTS : "participa_em"
    STUDY_TOPICS ||--o{ SCHEDULED_SESSIONS : "alocado_em"
    STUDY_TOPICS ||--o{ STUDY_EXECUTION_LOGS : "acumula_em"

    SCHEDULED_SESSIONS |o--o| STUDY_EXECUTION_LOGS : "encerra_com"

    STUDY_PLANS {
        uuid id PK
        varchar title
        varchar target_exam
        varchar status
        varchar origin
        timestamptz created_at
        timestamptz updated_at
    }

    STUDY_TOPICS {
        uuid id PK
        uuid plan_id FK
        varchar block
        varchar subject
        varchar title
        varchar priority
        int display_order
        text recommended_action
        int question_goal
        varchar status
        boolean archived
        timestamptz created_at
        timestamptz updated_at
    }

    CYCLIC_SCHEDULES {
        uuid id PK
        uuid plan_id FK
        varchar name
        varchar status
        date start_date
        varchar timezone
        smallint available_days_mask
        int slots_per_day
        int projection_horizon_days
        timestamptz created_at
        timestamptz updated_at
    }

    SCHEDULE_CYCLE_SLOTS {
        uuid id PK
        uuid schedule_id FK
        uuid topic_id FK
        int slot_order
    }

    SCHEDULE_SLOT_WINDOWS {
        uuid id PK
        uuid schedule_id FK
        int slot_index
        time start_time
        time end_time
        boolean crosses_midnight
    }

    SCHEDULE_CALENDAR_EXCEPTIONS {
        uuid id PK
        uuid schedule_id FK
        date exception_date
        varchar exception_type
        varchar reason
    }

    SCHEDULED_SESSIONS {
        uuid id PK
        uuid plan_id FK
        uuid schedule_id FK
        uuid topic_id FK
        date scheduled_date
        int slot_index
        timestamptz planned_start_at
        timestamptz planned_end_at
        int cycle_round
        int cycle_position
        boolean is_reabsorbed
        int reabsorbed_order
        varchar status
        timestamptz created_at
        timestamptz updated_at
    }

    STUDY_EXECUTION_LOGS {
        uuid id PK
        uuid plan_id FK
        uuid schedule_id FK
        uuid scheduled_session_id FK
        uuid topic_id FK
        varchar topic_subject_snapshot
        varchar topic_title_snapshot
        varchar topic_block_snapshot
        varchar schedule_name_snapshot
        varchar execution_source
        timestamptz planned_start_at
        timestamptz planned_end_at
        timestamptz actual_start_at
        timestamptz actual_end_at
        timestamptz recorded_at
        varchar outcome
        int questions_done
        int questions_correct
        varchar reschedule_strategy
        varchar resulting_topic_status
    }
```

---

## 2. Enums Canônicos de Domínio

| Enum | Valores | Descrição |
|---|---|---|
| `PlanStatus` | `ATIVO`, `ARQUIVADO` | Estado de ciclo de vida do Plano de Estudos. |
| `PlanOrigin` | `MANUAL`, `AI_GENERATED` | Origem do plano no contrato canônico (`MANUAL` no MVP; `AI_GENERATED` suportado contratualmente para o futuro). |
| `ParetoBlock` | `PRINCIPAL`, `BAIXO_RISCO` | Partição mutuamente exclusiva Pareto 80/20 (`FR-004`). |
| `TopicPriority` | `ALTA`, `MEDIA`, `BAIXA` | Peso de impacto do tópico dentro do bloco (`ALTA = 1`, `MEDIA = 2`, `BAIXA = 3` para ordenação). |
| `TopicStatus` | `NAO_INICIADO`, `EM_ANDAMENTO`, `DOMINADO` | Progresso qualitativo do tópico; `DOMINADO` exclui o tópico das projeções futuras do ciclo (`FR-008`). |
| `ScheduleStatus` | `ATIVO`, `PAUSADO`, `ARQUIVADO` | Estado do Cronograma Cíclico (`FR-006`). |
| `CalendarExceptionType` | `BLOCKED`, `AVAILABLE` | Sobrescreve o padrão semanal em uma data específica (folga extra ou dia extra liberado). |
| `SessionStatus` | `PENDENTE`, `CONCLUIDO`, `NAO_CONCLUIDO` | Estado operacional de um evento agendado no calendário. |
| `ExecutionSource` | `SCHEDULED_SESSION`, `PUNCTUAL_STUDY` | Diferencia check-in de sessão agendada vs. consulta pontual avulsa (ex.: `BAIXO_RISCO`). |
| `ExecutionOutcome` | `CONCLUIDO`, `NAO_CONCLUIDO` | Desfecho gravado no histórico imutável. |
| `RescheduleStrategy` | `PUSH_QUEUE`, `REABSORB_CIRCULAR`, `KEEP_AS_IS` | Obrigatório quando `outcome == NAO_CONCLUIDO`; nulo quando `outcome == CONCLUIDO`. |
| `KpiScope` | `PRINCIPAL`, `CONSOLIDADO` | Recorte de agregação dos 4 KPIs globais (`PRINCIPAL` como padrão obrigatório — `FR-012`). |

---

## 3. Detalhamento das Entidades, Restrições e Índices (PostgreSQL / Flyway)

### 3.1 `study_plans` (Plano de Estudos)
| Coluna | Tipo PostgreSQL | Restrições | Regra de Negócio |
|---|---|---|---|
| `id` | `UUID` | `PK` | Identificador estável gerado no domínio. |
| `title` | `VARCHAR(160)` | `NOT NULL`, `LENGTH(TRIM(title)) > 0` | Título do plano de estudos. |
| `target_exam` | `VARCHAR(160)` | `NOT NULL`, `LENGTH(TRIM(target_exam)) > 0` | Concurso / banca alvo (texto livre — `FR-001`). |
| `status` | `VARCHAR(20)` | `NOT NULL`, `CHECK (status IN ('ATIVO','ARQUIVADO'))` | Inicia como `ATIVO`. |
| `origin` | `VARCHAR(20)` | `NOT NULL`, `CHECK (origin IN ('MANUAL','AI_GENERATED'))` | Imutável após criação (`MANUAL` via UI no MVP; `AI_GENERATED` via contrato). |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Data e hora exata de criação. |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Atualizado em edições de metadados/status. |

- **Regra de exclusão (`FR-005`)**: exclusão física (`DELETE`) é permitida **apenas** se não existir nenhum registro em `study_execution_logs` para o `plan_id`. Caso exista histórico, a API retorna `409 Conflict` orientando o uso de arquivamento (`status = ARQUIVADO`).

### 3.2 `study_topics` (Tópico de Estudo)
| Coluna | Tipo PostgreSQL | Restrições | Regra de Negócio |
|---|---|---|---|
| `id` | `UUID` | `PK` | Identificador estável. |
| `plan_id` | `UUID` | `NOT NULL`, `FK -> study_plans(id) ON DELETE CASCADE` | Plano proprietário. |
| `block` | `VARCHAR(20)` | `NOT NULL`, `CHECK (block IN ('PRINCIPAL','BAIXO_RISCO'))` | Separação Pareto 80/20 obrigatória. |
| `subject` | `VARCHAR(120)` | `NOT NULL`, `LENGTH(TRIM(subject)) > 0` | Matéria (ex.: Direito Administrativo). |
| `title` | `VARCHAR(240)` | `NOT NULL`, `LENGTH(TRIM(title)) > 0` | Assunto / Tópico exato. |
| `priority` | `VARCHAR(10)` | `NOT NULL`, `CHECK (priority IN ('ALTA','MEDIA','BAIXA'))` | Prioridade dentro do bloco. |
| `display_order` | `INTEGER` | `NOT NULL`, `CHECK (display_order >= 0)` | Ordem explícita definida pelo usuário dentro do bloco. |
| `recommended_action` | `TEXT` | `NOT NULL`, `LENGTH(TRIM(recommended_action)) > 0` | Ação Recomendada para o Perfil (`FR-003`). |
| `question_goal` | `INTEGER` | `NOT NULL`, `CHECK (question_goal >= 0)` | Meta de Questões (`>= 0`). |
| `status` | `VARCHAR(20)` | `NOT NULL`, `CHECK (status IN ('NAO_INICIADO','EM_ANDAMENTO','DOMINADO'))` | Inicia sempre em `NAO_INICIADO`. |
| `archived` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Proteção histórica (`FR-005`): inativa o tópico sem apagar execuções. |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Timestamp de criação. |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Timestamp de atualização. |

- **Índices**:
  - `idx_study_topics_plan_block_order ON study_topics(plan_id, block, archived, display_order)`
- **Regras de negócio**:
  - Ordenação padrão no Bloco `PRINCIPAL`: prioridade (`ALTA` -> `MEDIA` -> `BAIXA`) seguida de `display_order ASC` (ou ordenação customizada mantida por `display_order` quando o usuário reordena manualmente dentro do bloco).
  - Exclusão física bloqueada com `409 Conflict` se houver registros em `study_execution_logs` para o `topic_id`; o usuário deve acionar arquivamento (`archived = true`), o qual remove o tópico de futuras sessões `PENDENTE` preservando 100% do histórico.
  - Mudança de `status` para `DOMINADO` (ou de `DOMINADO` para `EM_ANDAMENTO`/`NAO_INICIADO`) dispara recálculo das sessões futuras `PENDENTE` dos cronogramas ativos que referenciam esse tópico (`FR-008`, `FR-009`).

### 3.3 `cyclic_schedules` (Cronograma Cíclico)
| Coluna | Tipo PostgreSQL | Restrições | Regra de Negócio |
|---|---|---|---|
| `id` | `UUID` | `PK` | Identificador estável. |
| `plan_id` | `UUID` | `NOT NULL`, `FK -> study_plans(id) ON DELETE CASCADE` | Plano de Estudos vinculado (múltiplos cronogramas podem compartilhar o mesmo `plan_id`). |
| `name` | `VARCHAR(120)` | `NOT NULL`, `LENGTH(TRIM(name)) > 0` | Nome do cronograma (ex.: "Turno Manhã — Núcleo 80/20"). |
| `status` | `VARCHAR(20)` | `NOT NULL`, `CHECK (status IN ('ATIVO','PAUSADO','ARQUIVADO'))` | Inicia como `ATIVO`. |
| `start_date` | `DATE` | `NOT NULL` | Data de início do ciclo no fuso `timezone`. |
| `timezone` | `VARCHAR(64)` | `NOT NULL` | Fuso IANA (ex.: `America/Sao_Paulo`). |
| `available_days_mask` | `SMALLINT` | `NOT NULL`, `CHECK (available_days_mask BETWEEN 1 AND 127)` | Bitmask ISO-8601 (`bit 0 = SEG` .. `bit 6 = DOM`). Exige ao menos 1 dia disponível (ou exceção `AVAILABLE`). |
| `slots_per_day` | `INTEGER` | `NOT NULL`, `CHECK (slots_per_day >= 1 AND slots_per_day <= 12)` | Quantidade de slots projetados por dia disponível. |
| `projection_horizon_days` | `INTEGER` | `NOT NULL DEFAULT 28`, `CHECK (projection_horizon_days BETWEEN 7 AND 90)` | Janela mínima de projeção futura. |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Timestamp de criação. |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Timestamp de atualização. |

- **Regra de exclusão (`Edge Cases`)**: se o cronograma possui registros em `study_execution_logs`, exclusão física é bloqueada (`409 Conflict`) e substituída por `ARQUIVADO` (que remove/cancela apenas sessões futuras `PENDENTE` e preserva todo o histórico).

### 3.4 `schedule_cycle_slots` (Ordem dos Tópicos no Ciclo)
| Coluna | Tipo PostgreSQL | Restrições | Regra de Negócio |
|---|---|---|---|
| `id` | `UUID` | `PK` | Identificador da posição do slot. |
| `schedule_id` | `UUID` | `NOT NULL`, `FK -> cyclic_schedules(id) ON DELETE CASCADE` | Cronograma proprietário. |
| `topic_id` | `UUID` | `NOT NULL`, `FK -> study_topics(id) ON DELETE RESTRICT` | Tópico vinculado ao mesmo `plan_id` do cronograma (validado no domínio). |
| `slot_order` | `INTEGER` | `NOT NULL`, `CHECK (slot_order >= 0)` | Ordem de rotação (permite repetir um tópico de alta prioridade mais de uma vez no mesmo ciclo, se o usuário desejar). |

- **Constraint**: `UNIQUE (schedule_id, slot_order)`.
- **Regra `FR-008`**: na criação sugerida do ciclo, apenas tópicos `PRINCIPAL` não arquivados e não `DOMINADO` são pré-selecionados; tópicos `BAIXO_RISCO` só entram se incluídos explicitamente pelo usuário na lista de slots. Um cronograma ativo precisa ter ao menos 1 slot configurado.

### 3.5 `schedule_slot_windows` (Janelas de Horário Padrão por Slot do Dia)
| Coluna | Tipo PostgreSQL | Restrições | Regra de Negócio |
|---|---|---|---|
| `id` | `UUID` | `PK` | Identificador da janela. |
| `schedule_id` | `UUID` | `NOT NULL`, `FK -> cyclic_schedules(id) ON DELETE CASCADE` | Cronograma proprietário. |
| `slot_index` | `INTEGER` | `NOT NULL`, `CHECK (slot_index >= 0)` | Índice do slot dentro do dia (`0 .. slots_per_day - 1`). |
| `start_time` | `TIME` | `NOT NULL` | Hora local de início prevista (ex.: `19:00`). |
| `end_time` | `TIME` | `NOT NULL` | Hora local de fim prevista (ex.: `20:30` ou `00:30`). |
| `crosses_midnight` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Quando `true`, `planned_end_at` cai em `scheduled_date + 1`. Constraint: `(crosses_midnight = false AND end_time > start_time) OR (crosses_midnight = true AND end_time <> start_time)`. |

- **Constraint**: `UNIQUE (schedule_id, slot_index)`. Deve existir exatamente 1 janela para cada `slot_index` de `0` até `slots_per_day - 1`.

### 3.6 `schedule_calendar_exceptions` (Exceções de Calendário: Folgas ou Dias Extras)
| Coluna | Tipo PostgreSQL | Restrições | Regra de Negócio |
|---|---|---|---|
| `id` | `UUID` | `PK` | Identificador. |
| `schedule_id` | `UUID` | `NOT NULL`, `FK -> cyclic_schedules(id) ON DELETE CASCADE` | Cronograma proprietário. |
| `exception_date` | `DATE` | `NOT NULL` | Data local no `timezone` do cronograma. |
| `exception_type` | `VARCHAR(16)` | `NOT NULL`, `CHECK (exception_type IN ('BLOCKED','AVAILABLE'))` | Bloqueia dia normalmente ativo ou libera dia normalmente de folga. |
| `reason` | `VARCHAR(160)` | `NULL` | Motivo opcional (ex.: "Feriado", "Plantão"). |

- **Constraint**: `UNIQUE (schedule_id, exception_date)`.

### 3.7 `scheduled_sessions` (Sessão Programada / Evento no Calendário)
| Coluna | Tipo PostgreSQL | Restrições | Regra de Negócio |
|---|---|---|---|
| `id` | `UUID` | `PK` | Identificador estável do evento. |
| `plan_id` | `UUID` | `NOT NULL`, `FK -> study_plans(id) ON DELETE CASCADE` | Plano de estudos. |
| `schedule_id` | `UUID` | `NOT NULL`, `FK -> cyclic_schedules(id) ON DELETE RESTRICT` | Cronograma gerador. |
| `topic_id` | `UUID` | `NOT NULL`, `FK -> study_topics(id) ON DELETE RESTRICT` | Tópico previsto no evento. |
| `scheduled_date` | `DATE` | `NOT NULL` | Data lógica de agendamento (data de início no fuso do cronograma). |
| `slot_index` | `INTEGER` | `NOT NULL`, `CHECK (slot_index >= 0)` | Posição do slot no dia (para ordenação determinística). |
| `planned_start_at` | `TIMESTAMPTZ` | `NOT NULL` | Data e hora de início prevista do evento. |
| `planned_end_at` | `TIMESTAMPTZ` | `NOT NULL`, `CHECK (planned_end_at > planned_start_at)` | Data e hora de fim prevista (`fim > início`, suportando virada de meia-noite). |
| `cycle_round` | `INTEGER` | `NOT NULL`, `CHECK (cycle_round >= 1)` | Número da volta do ciclo a que o evento pertence. |
| `cycle_position` | `INTEGER` | `NOT NULL`, `CHECK (cycle_position >= 0)` | Índice da posição do slot no ciclo. |
| `is_reabsorbed` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Marca sessões reinseridas pela estratégia `REABSORB_CIRCULAR`. |
| `reabsorbed_order` | `INTEGER` | `NULL` | Sequência FIFO determinística para múltiplos tópicos reabsorvidos na mesma volta. |
| `status` | `VARCHAR(20)` | `NOT NULL`, `CHECK (status IN ('PENDENTE','CONCLUIDO','NAO_CONCLUIDO'))` | Apenas `PENDENTE` pode ser editado/reprojetado; estados finais são imutáveis. |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Timestamp de criação. |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Timestamp da última alteração enquanto `PENDENTE` ou no encerramento. |

- **Índices**:
  - `idx_scheduled_sessions_schedule_status_start ON scheduled_sessions(schedule_id, status, planned_start_at)`
  - `idx_scheduled_sessions_date_status ON scheduled_sessions(scheduled_date, status, planned_start_at)`
  - `idx_scheduled_sessions_plan_start ON scheduled_sessions(plan_id, planned_start_at)`

### 3.8 `study_execution_logs` (Registro de Histórico Imutável — Append-Only)
| Coluna | Tipo PostgreSQL | Restrições | Regra de Negócio |
|---|---|---|---|
| `id` | `UUID` | `PK` | Identificador estável do registro histórico. |
| `plan_id` | `UUID` | `NOT NULL`, `FK -> study_plans(id) ON DELETE RESTRICT` | Plano de origem. |
| `schedule_id` | `UUID` | `NULL`, `FK -> cyclic_schedules(id) ON DELETE RESTRICT` | Preenchido quando `execution_source = SCHEDULED_SESSION`; nulo em `PUNCTUAL_STUDY`. |
| `scheduled_session_id` | `UUID` | `NULL`, `UNIQUE`, `FK -> scheduled_sessions(id) ON DELETE RESTRICT` | Garante no máximo 1 encerramento imutável por sessão agendada. |
| `topic_id` | `UUID` | `NOT NULL`, `FK -> study_topics(id) ON DELETE RESTRICT` | Tópico estudado ou não concluído. |
| `topic_subject_snapshot` | `VARCHAR(120)` | `NOT NULL` | Snapshot da matéria no momento do registro. |
| `topic_title_snapshot` | `VARCHAR(240)` | `NOT NULL` | Snapshot do assunto/tópico no momento do registro. |
| `topic_block_snapshot` | `VARCHAR(20)` | `NOT NULL`, `CHECK (topic_block_snapshot IN ('PRINCIPAL','BAIXO_RISCO'))` | Snapshot do bloco no momento do registro. |
| `schedule_name_snapshot` | `VARCHAR(120)` | `NULL` | Snapshot do nome do cronograma (quando aplicável). |
| `execution_source` | `VARCHAR(24)` | `NOT NULL`, `CHECK (execution_source IN ('SCHEDULED_SESSION','PUNCTUAL_STUDY'))` | Origem do registro. |
| `planned_start_at` | `TIMESTAMPTZ` | `NULL` | Início planejado (obrigatório para `SCHEDULED_SESSION`). |
| `planned_end_at` | `TIMESTAMPTZ` | `NULL` | Fim planejado (obrigatório para `SCHEDULED_SESSION`). |
| `actual_start_at` | `TIMESTAMPTZ` | `NULL` | Início efetivo estudado (obrigatório para `CONCLUIDO`). |
| `actual_end_at` | `TIMESTAMPTZ` | `NULL` | Fim efetivo estudado (obrigatório para `CONCLUIDO`, `actual_end_at > actual_start_at`). |
| `recorded_at` | `TIMESTAMPTZ` | `NOT NULL` | Data e hora exata em que o usuário confirmou o registro. |
| `outcome` | `VARCHAR(20)` | `NOT NULL`, `CHECK (outcome IN ('CONCLUIDO','NAO_CONCLUIDO'))` | Desfecho do evento. |
| `questions_done` | `INTEGER` | `NOT NULL`, `CHECK (questions_done >= 0)` | Questões realizadas (`0` permitido para teoria/revisão; sempre `0` para `NAO_CONCLUIDO`). |
| `questions_correct` | `INTEGER` | `NOT NULL`, `CHECK (questions_correct >= 0 AND questions_correct <= questions_done)` | Acertos reais (`<= questions_done`). |
| `reschedule_strategy` | `VARCHAR(24)` | `NULL`, `CHECK (reschedule_strategy IN ('PUSH_QUEUE','REABSORB_CIRCULAR','KEEP_AS_IS'))` | Obrigatório quando `outcome = NAO_CONCLUIDO`; nulo quando `outcome = CONCLUIDO`. |
| `resulting_topic_status` | `VARCHAR(20)` | `NOT NULL`, `CHECK (resulting_topic_status IN ('NAO_INICIADO','EM_ANDAMENTO','DOMINADO'))` | Status do tópico após o registro. |

- **Constraints compostas no PostgreSQL**:
  - `CHECK ((outcome = 'CONCLUIDO' AND reschedule_strategy IS NULL AND actual_start_at IS NOT NULL AND actual_end_at IS NOT NULL AND actual_end_at > actual_start_at) OR (outcome = 'NAO_CONCLUIDO' AND reschedule_strategy IS NOT NULL AND questions_done = 0 AND questions_correct = 0))`
  - `CHECK ((execution_source = 'SCHEDULED_SESSION' AND schedule_id IS NOT NULL AND scheduled_session_id IS NOT NULL AND planned_start_at IS NOT NULL AND planned_end_at IS NOT NULL) OR (execution_source = 'PUNCTUAL_STUDY' AND outcome = 'CONCLUIDO' AND scheduled_session_id IS NULL))`
- **Trigger de Imutabilidade (PostgreSQL / Flyway)**:
  - `BEFORE UPDATE OR DELETE ON study_execution_logs FOR EACH ROW EXECUTE FUNCTION prevent_execution_log_mutation();` (lança exceção `ERRCODE = 'restrict_violation'`), reforçando o Princípio III no nível do SGBD.
- **Índices**:
  - `idx_exec_log_plan_topic_outcome ON study_execution_logs(plan_id, topic_id, outcome)`
  - `idx_exec_log_plan_recorded ON study_execution_logs(plan_id, recorded_at DESC)`
  - `idx_exec_log_topic_recorded ON study_execution_logs(topic_id, recorded_at DESC)`

---

## 4. Transições de Estado e Invariantes

### 4.1 Estado da Sessão Programada (`ScheduledSession`)
```mermaid
stateDiagram-v2
    [*] --> PENDENTE : Projeção do ciclo
    PENDENTE --> PENDENTE : Editar período (fim > início) / Reprojetar ciclo
    PENDENTE --> CONCLUIDO : Check-in (grava StudyExecutionLog imutável)
    PENDENTE --> NAO_CONCLUIDO : Não concluído + Estratégia (grava StudyExecutionLog imutável)
    CONCLUIDO --> [*] : Estado terminal imutável
    NAO_CONCLUIDO --> [*] : Estado terminal imutável
```

### 4.2 Estado do Tópico (`StudyTopic`)
```mermaid
stateDiagram-v2
    [*] --> NAO_INICIADO : Cadastro (MANUAL ou AI_GENERATED)
    NAO_INICIADO --> EM_ANDAMENTO : Primeiro check-in CONCLUIDO ou edição manual
    NAO_INICIADO --> DOMINADO : Check-in CONCLUIDO com DOMINADO ou edição manual
    EM_ANDAMENTO --> DOMINADO : Check-in ou edição (sai das projeções futuras do ciclo)
    DOMINADO --> EM_ANDAMENTO : Reativação manual (retorna às projeções futuras do ciclo)
    DOMINADO --> NAO_INICIADO : Reativação manual (retorna às projeções futuras do ciclo)
```

---

## 5. Regras Matemáticas Determinísticas de KPIs (`ParetoKpiCalculator`)

Dado um `planId` e um `KpiScope` (`PRINCIPAL` por padrão, ou `CONSOLIDADO`):

1. **Conjunto de Tópicos do Escopo (`T_scope`)**:
   - Se `scope == PRINCIPAL`: tópicos do plano onde `topic.block == PRINCIPAL` e (`topic.archived == false` OU o tópico possui execuções `CONCLUIDO` em `study_execution_logs`).
   - Se `scope == CONSOLIDADO`: todos os tópicos do plano (`PRINCIPAL` e `BAIXO_RISCO`) onde (`topic.archived == false` OU possui execuções `CONCLUIDO`).
   - *Nota de consistência*: se um tópico arquivado tem histórico, ele mantém sua contribuição nas execuções reais; para `meta_i`, tópicos ativos usam `topic.question_goal`, enquanto tópicos arquivados usam `topic.question_goal` preservado apenas se possuírem histórico (ou `0` caso nunca executados, já que tópicos sem histórico são deletados fisicamente e nunca arquivados). Como `FR-005` só arquiva tópicos que possuem histórico, a soma dos contadores visíveis nos tópicos bate 100% com o topo (`SC-003`).
2. **Contadores derivados por tópico `i`** (exclusivamente de `study_execution_logs` com `outcome == CONCLUIDO`):
   - `realizadas_i = SUM(log.questions_done)` (inteiro `>= 0`)
   - `acertos_i = SUM(log.questions_correct)` (inteiro `>= 0`, sempre `<= realizadas_i`)
   - `taxaAcertos_i = realizadas_i == 0 ? 0.0 : round1((acertos_i * 100) / realizadas_i)` (com `hasAttempts = realizadas_i > 0`)
3. **4 KPIs Globais do Plano no `scope` ativo**:
   - **`metaTotalQuestoes`** = $\sum_{i \in T_{scope}} \text{meta}_i$
   - **`questoesRealizadas`** = $\sum_{i \in T_{scope}} \text{realizadas}_i$
   - **`progressoGeralPercent`**:
     - Se `metaTotalQuestoes == 0`: `0.0`
     - Caso contrário: $\text{round}_1\!\left(\frac{\sum_{i \in T_{scope}} \min(\text{realizadas}_i, \text{meta}_i)}{\text{metaTotalQuestoes}} \times 100\right)$ (`RoundingMode.HALF_UP`, intervalo garantido `[0.0, 100.0]`)
   - **`mediaAcertosPercent`**:
     - Se `questoesRealizadas == 0`: `0.0` (com `hasAnsweredQuestions = false`)
     - Caso contrário: $\text{round}_1\!\left(\frac{\sum_{i \in T_{scope}} \text{acertos}_i}{\text{questoesRealizadas}} \times 100\right)$ (`RoundingMode.HALF_UP`, intervalo garantido `[0.0, 100.0]`)

---

## 6. Contrato Canônico de Ingestão (`StudyPlanDraft` & `PlanIngestionService`)

Para cumprir o **Princípio I** (`FR-001`, `FR-002`, `SC-006`):

- **`StudyPlanDraft`** (objeto de valor imutável / Java `record` no pacote `domain.ingestion`):
  - `title: String` (obrigatório)
  - `targetExam: String` (obrigatório)
  - `origin: PlanOrigin` (`MANUAL` ou `AI_GENERATED`, obrigatório)
  - `topics: List<StudyTopicDraft>` (opcional na criação vazia via formulário manual; preenchida em lote em importações futuras de IA ou testes de contrato), onde cada `StudyTopicDraft` contém:
    - `block: ParetoBlock` (`PRINCIPAL` | `BAIXO_RISCO`)
    - `subject: String`
    - `title: String`
    - `priority: TopicPriority` (`ALTA` | `MEDIA` | `BAIXA`)
    - `displayOrder: int` (`>= 0`)
    - `recommendedAction: String`
    - `questionGoal: int` (`>= 0`)
- **`PlanIngestionService`** (porta única de entrada no domínio):
  - `StudyPlan ingest(StudyPlanDraft draft)` — valida todas as invariantes canônicas, inicializa todos os tópicos com `status = NAO_INICIADO` e `archived = false`, persiste `StudyPlan` e seus `StudyTopic`s atomicamente e retorna o agregado persistido.
  - A API REST do MVP (`POST /api/v1/plans`) constrói `StudyPlanDraft` fixando `origin = PlanOrigin.MANUAL` (impedindo criação de plano `AI_GENERATED` pela UI manual do MVP), enquanto testes de contrato invocam diretamente `PlanIngestionService.ingest(draftComAiGenerated)` comprovando `SC-006` com zero acoplamento entre origem e execução.

