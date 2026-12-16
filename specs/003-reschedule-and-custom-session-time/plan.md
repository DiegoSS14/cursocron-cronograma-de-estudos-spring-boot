# Implementation Plan: Reagendamento Flexível e Horário Personalizado

**Branch**: `003-reschedule-and-custom-session-time` (planejado a partir do estado atual) | **Date**: 2026-12-16
**Input**: Requisitos definidos pelo usuário para as 3 opções de reagendamento (próximo dia com horário customizado + aviso de conflito, manter como está, cascata estendendo `endDate`) e edição de horário no calendário.

## Summary
Evoluir o fluxo de sessão não concluída (`MissedSessionModal` + `DefaultCyclicScheduleEngine` + `SessionExecutionService`) para suportar:
1. Jogar a atividade para o próximo dia no horário escolhido pelo usuário, com aviso discreto de conflitos, sem alterar os outros dias.
2. Manter como está (`KEEP_AS_IS`, já existente).
3. Empurrar toda a fila em cascata estendendo automaticamente a `endDate` do cronograma quando necessário.
4. Permitir clicar em qualquer sessão pendente no calendário para personalizar seu horário.

## Technical Context
- **Backend**: Java 25 / Spring Boot (`DefaultCyclicScheduleEngine`, `SessionExecutionService`, `ScheduledSession`, `CyclicSchedule`).
- **Frontend**: Next.js / React / TypeScript (`MissedSessionModal.tsx`, `calendar/page.tsx`, `executionSchemas.ts`).
- **Storage**: PostgreSQL (tabela `scheduled_sessions` e `cyclic_schedules`).
- **Testing**: JUnit 5 (testes unitários determinísticos no motor de cronograma e testes de integração).

## Constitution Check
- **Princípio I (Separação Plano vs Execução)**: Respeitado — alterações restritas ao domínio de execução e cronograma.
- **Princípio II (Pareto 80/20)**: Respeitado — não altera a separação de blocos.
- **Princípio III (Integridade do Cronograma e Imutabilidade Histórica)**: Respeitado — sessões encerradas permanecem imutáveis no `StudyExecutionLog`; as 3 estratégias continuam determinísticas.
- **Princípio IV (KPIs Determinísticos)**: Respeitado.
- **Princípio V (MVP e Mobile-First)**: Respeitado — controles simples de horário e aviso discreto nos modais existentes.

## Project Structure (Arquivos Impactados)

### Backend
- `backend/src/main/java/com/cursocron/domain/model/RescheduleStrategy.java`
- `backend/src/main/java/com/cursocron/domain/schedule/RescheduleOutcome.java`
- `backend/src/main/java/com/cursocron/domain/schedule/DefaultCyclicScheduleEngine.java`
- `backend/src/main/java/com/cursocron/application/usecase/SessionExecutionService.java`
- `backend/src/main/java/com/cursocron/interfaces/rest/SessionExecutionController.java` (novo endpoint `PATCH /sessions/{id}/time` e extensão do miss)

### Frontend
- `frontend/src/lib/api/types.ts` e `frontend/src/lib/validation/executionSchemas.ts`
- `frontend/src/components/today/MissedSessionModal.tsx` (seletor de horário + aviso discreto de conflitos na Opção 1)
- `frontend/src/app/calendar/page.tsx` (clique na sessão pendente para editar horário)
