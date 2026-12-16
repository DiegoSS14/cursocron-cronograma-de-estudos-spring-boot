# Data Model: Reagendamento Flexível e Horário Personalizado

## Entidades Impactadas

### 1. `CyclicSchedule`
- **`endDate` (`LocalDate`)**: Passa a poder ser estendida automaticamente quando a estratégia `PUSH_QUEUE` precisar de dias além da data fim original para alocar todas as sessões pendentes em cascata.

### 2. `ScheduledSession`
- **`plannedStartAt` (`OffsetDateTime`)** e **`plannedEndAt` (`OffsetDateTime`)**:
  - Na Opção 1 (jogar para o próximo dia com horário customizado), recebem o horário escolhido pelo usuário.
  - Na edição direta pelo calendário, podem ser atualizados para qualquer horário válido (`plannedEndAt > plannedStartAt`) enquanto `status == PENDENTE`.
- **`slotIndex` (`int`)**:
  - Na Opção 1, caso o próximo dia já possua sessões, recebe `max(slotIndex do dia) + 1` para evitar colisão de chave única `(schedule_id, scheduled_date, slot_index)`.

### 3. `RescheduleOutcome` (Domínio)
- Adicionar campo opcional `LocalDate updatedScheduleEndDate` (null quando a data fim não muda).
