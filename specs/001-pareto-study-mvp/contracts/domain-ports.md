# Domain Ports & Canonical Contracts (Java 25)

**Feature Branch**: `001-pareto-study-mvp`
**Date**: 2026-12-15

Este documento define as fronteiras de contrato internas do núcleo de domínio Java 25 (pacote `com.cursocron.domain`), garantindo o cumprimento verificável dos Princípios I, II, III e IV da Constituição do CursoCron.

---

## 1. Porta de Ingestão de Planos (Desacoplamento Origem vs. Execução — Princípio I)

Toda criação de plano — seja pelo formulário manual no MVP (`MANUAL`) ou por um futuro adaptador de IA a partir de editais (`AI_GENERATED`) — passa exclusivamente por `PlanIngestionService` e pelo contrato imutável `StudyPlanDraft`.

```java
package com.cursocron.domain.ingestion;

public record StudyPlanDraft(
    String title,
    String targetExam,
    PlanOrigin origin, // MANUAL | AI_GENERATED
    List<StudyTopicDraft> topics
) {}

public record StudyTopicDraft(
    ParetoBlock block,           // PRINCIPAL | BAIXO_RISCO
    String subject,
    String title,
    TopicPriority priority,      // ALTA | MEDIA | BAIXA
    int displayOrder,            // >= 0
    String recommendedAction,
    int questionGoal             // >= 0
) {}

public interface PlanIngestionService {
    StudyPlan ingest(StudyPlanDraft draft);
}
```

### Garantias de Contrato (verificadas por `PlanOriginDecouplingContractTest` — `SC-006`)
1. `PlanIngestionService.ingest(...)` aceita tanto `PlanOrigin.MANUAL` quanto `PlanOrigin.AI_GENERATED` com exatamente as mesmas validações e regras de persistência.
2. O controlador REST do MVP (`PlanController`) mapeia `CreatePlanRequest` sempre com `PlanOrigin.MANUAL`, mantendo geração por IA fora do escopo do MVP (`FR-021`).
3. Nenhum serviço em `domain.schedule`, `domain.execution` ou `domain.kpi` importa ou inspeciona `PlanOrigin` ou DTOs de formulário manual.

---

## 2. Motor Determinístico de Cronograma Cíclico e Reagendamento (Princípio III)

Serviço de domínio puro (sem dependências de Spring ou JPA), 100% determinístico para o mesmo estado de entrada.

```java
package com.cursocron.domain.schedule;

public interface CyclicScheduleEngine {

    /**
     * Projeta sessões PENDENTE futuras a partir da configuração do cronograma,
     * preservando todas as sessões já encerradas (CONCLUIDO | NAO_CONCLUIDO)
     * e excluindo tópicos DOMINADO ou arquivados (FR-008, FR-009).
     */
    List<ScheduledSession> projectFutureSessions(
        CyclicSchedule schedule,
        List<StudyTopic> planTopics,
        List<ScheduledSession> existingSessions,
        LocalDate anchorDate,
        LocalDate horizonEndDate
    );

    /**
     * Aplica exatamente uma das 3 estratégias determinísticas (PUSH_QUEUE,
     * REABSORB_CIRCULAR ou KEEP_AS_IS) sobre uma sessão PENDENTE individual,
     * sem modificar nenhum registro passado e sem afetar outros cronogramas.
     */
    RescheduleOutcome applyMissedSessionStrategy(
        CyclicSchedule schedule,
        List<StudyTopic> planTopics,
        List<ScheduledSession> scheduleSessions,
        UUID targetSessionId,
        RescheduleStrategy strategy,
        LocalDate referenceDate,
        OffsetDateTime now
    );

    /**
     * Detecta sobreposições de intervalo [plannedStartAt, plannedEndAt) entre
     * sessões ativas (no mesmo cronograma ou entre múltiplos cronogramas)
     * sem excluir nem sobrescrever eventos (FR-007).
     */
    Map<UUID, List<UUID>> detectTimeConflicts(List<ScheduledSession> sessions);
}
```

### Invariantes Obrigatórias de `RescheduleOutcome`
- `closedSession`: sessão alvo marcada como `NAO_CONCLUIDO` (imutável a partir daqui).
- `immutableLogEntry`: novo `StudyExecutionLog` append-only com `outcome = NAO_CONCLUIDO`, `rescheduleStrategy = strategy`, `questionsDone = 0`, `questionsCorrect = 0`, `recordedAt = now`.
- `sessionsToRemove`: exclusivamente IDs de sessões futuras `PENDENTE` do mesmo cronograma substituídas pela nova projeção (nunca contém `CONCLUIDO` ou `NAO_CONCLUIDO`).
- `sessionsToCreateOrUpdate`: novas sessões `PENDENTE` calculadas deterministicamente no mesmo cronograma.

---

## 3. Calculador Determinístico de KPIs Pareto 80/20 (Princípios II e IV)

Serviço de domínio puro responsável pelo cálculo dos 4 KPIs globais e dos acumulados por tópico.

```java
package com.cursocron.domain.kpi;

public record TopicMetricsInput(
    UUID topicId,
    ParetoBlock block,
    int questionGoal,
    boolean archived,
    int questionsDone,
    int questionsCorrect
) {}

public record ParetoKpiSnapshot(
    UUID planId,
    KpiScope scope,                 // PRINCIPAL (padrão) | CONSOLIDADO
    int metaTotalQuestoes,
    int questoesRealizadas,
    BigDecimal progressoGeralPercent, // scale 1, HALF_UP, [0.0..100.0]
    BigDecimal mediaAcertosPercent,   // scale 1, HALF_UP, [0.0..100.0]
    boolean hasAnsweredQuestions
) {}

public interface ParetoKpiCalculator {
    ParetoKpiSnapshot calculate(
        UUID planId,
        KpiScope scope,
        List<TopicMetricsInput> topicMetrics
    );

    BigDecimal calculateTopicAccuracy(int questionsDone, int questionsCorrect);
}
```

### Invariantes Obrigatórias
- `scope == null` lança `IllegalArgumentException`; camadas de aplicação aplicam `KpiScope.PRINCIPAL` como valor padrão explícito.
- `metaTotalQuestoes == 0` -> `progressoGeralPercent = 0.0`.
- `questoesRealizadas == 0` -> `mediaAcertosPercent = 0.0`, `hasAnsweredQuestions = false`.
- `progressoGeralPercent` usa `min(questionsDone_i, questionGoal_i)` por tópico (`FR-011`).
- `questionsCorrect_i > questionsDone_i` ou valores `< 0` lançam `DomainValidationException`.

