# Research: Reagendamento Flexível e Horário Personalizado

## 1. Estratégias de Reagendamento de Sessão Não Concluída

- **Decision**: Manter 3 estratégias no `RescheduleStrategy` enum (`MOVE_TO_NEXT_DAY_WITH_TIME` ou adaptar `REABSORB_CIRCULAR`, `KEEP_AS_IS`, e `PUSH_QUEUE` com extensão de `endDate`).
- **Rationale**:
  - **Opção 1 (Jogar para o próximo dia no mesmo dia das atividades existentes, com horário customizado)**: Em vez de alterar toda a fila, cria uma sessão extra no próximo dia ativo (ou dia escolhido) com `slotIndex = max(slotIndex) + 1` naquele dia, usando `plannedStartAt` e `plannedEndAt` informados pelo usuário.
  - **Opção 2 (Manter como está)**: `KEEP_AS_IS` já atende 100% — apenas marca a sessão como `NAO_CONCLUIDO` no histórico imutável.
  - **Opção 3 (Empurrar fila em cascata estendendo a data fim)**: `applyPushQueue` já faz a cascata, mas hoje para em `schedule.endDate()`. Ao permitir que `collectNextFreeSlots` avance além de `endDate` até alocar todos os `itemsToPlace` e retorne a nova `endDate`, o `SessionExecutionService` pode atualizar e persistir o `CyclicSchedule` com a nova `endDate`.
- **Alternatives considered**: Criar uma nova tabela de "sessões avulsas" separada de `ScheduledSession` — rejeitado porque `ScheduledSession` já possui `plannedStartAt`, `plannedEndAt` e `slotIndex` individuais.

## 2. Aviso Discreto de Conflito de Horário

- **Decision**: Calcular conflitos de horário no frontend (usando as sessões já carregadas do calendário/dia seguinte) e exibir um aviso não-bloqueante listando os horários ocupados e o nome da matéria/tópico.
- **Rationale**: O usuário pediu explicitamente apenas um **aviso discreto** ("apresentar um aviso caso aquele horário já esteja sendo usado, mostrando de forma discreta quais horários estão ocupados e com o que"), sem bloquear a ação.

## 3. Edição de Horário Diretamente no Calendário

- **Decision**: Adicionar endpoint `PATCH /api/v1/sessions/{sessionId}/time` no backend para atualizar `plannedStartAt` e `plannedEndAt` de sessões com status `PENDENTE`.
- **Rationale**: Permite que o usuário clique em qualquer sessão pendente no calendário e ajuste seu horário livremente sem afetar o restante do cronograma.
