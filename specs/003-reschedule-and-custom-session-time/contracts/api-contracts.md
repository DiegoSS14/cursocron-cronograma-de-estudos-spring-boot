# API Contracts: Reagendamento Flexível e Horário Personalizado

## 1. Reagendar Sessão Não Concluída
**Endpoint existente**: `POST /api/v1/sessions/{sessionId}/miss` (ou endpoint equivalente de `SessionExecutionController`)

### Request Body (extensão)
```json
{
  "strategy": "PUSH_QUEUE | REABSORB_CIRCULAR | KEEP_AS_IS | MOVE_NEXT_DAY_CUSTOM_TIME",
  "plannedStartAt": "2026-12-17T19:00:00-03:00",
  "plannedEndAt": "2026-12-17T20:00:00-03:00"
}
```
- `plannedStartAt` e `plannedEndAt`: opcionais; obrigatórios apenas quando `strategy` for a opção de jogar para o próximo dia com horário personalizado.

## 2. Personalizar Horário de Sessão no Calendário
**Novo Endpoint**: `PATCH /api/v1/sessions/{sessionId}/time`

### Request Body
```json
{
  "plannedStartAt": "2026-12-17T14:00:00-03:00",
  "plannedEndAt": "2026-12-17T15:30:00-03:00"
}
```
### Regras de Validação
- Sessão deve existir e estar com status `PENDENTE`.
- `plannedEndAt` deve ser estritamente posterior a `plannedStartAt`.
- Retorna `200 OK` com a `ScheduledSessionResponse` atualizada.
