# Contrato REST – Delta de Cronogramas

Delta sobre [001 openapi.yaml](../../001-pareto-study-mvp/contracts/openapi.yaml) (`/schedules`). Endpoints e paths inalterados; apenas os corpos mudam. Atualizar o `openapi.yaml` na implementação.

## `POST /schedules` · `PUT /schedules/{id}` — request

```json
{
  "planId": "uuid",                 // só no POST
  "name": "Rotina Dezembro",
  "startDate": "2026-12-15",
  "endDate": "2026-12-31",          // NOVO, obrigatório
  "timezone": "America/Sao_Paulo",
  "weekDays": [                     // NOVO; dias ausentes ou com slots [] = indisponíveis
    {
      "dayOfWeek": "MONDAY",
      "slots": [
        { "startTime": "19:00", "endTime": "20:30", "crossesMidnight": false, "topicId": "uuid" }
      ]
    }
  ],
  "calendarExceptions": [
    { "exceptionDate": "2026-12-20", "exceptionType": "AVAILABLE", "reason": "Folga", "sourceDayOfWeek": "SATURDAY" }
  ],
  "referenceDate": "2026-12-15"     // só no PUT (inalterado)
}
```

**Removidos**: `availableDaysOfWeek`, `slotsPerDay`, `slotWindows`, `cycleTopicIds`, `projectionHorizonDays`.

Validações (400 `DomainValidationException`, campo indicado em `field`):

| field | Regra |
|-------|-------|
| `endDate` | obrigatório; `≥ startDate`; `≤ startDate + 1 ano` |
| `weekDays` | `dayOfWeek` único; ≥ 1 slot no total (ATIVO) |
| `weekDays[d].slots` | ≤ 12; sem sobreposição |
| `weekDays[d].slots[i].endTime` | `> startTime` salvo `crossesMidnight`; `≠ startTime` |
| `weekDays[d].slots[i].topicId` | tópico do plano; elegível se ATIVO |
| `calendarExceptions[i].sourceDayOfWeek` | obrigatório se `AVAILABLE` em dia sem slots |

## Response (`CyclicScheduleDetailResponse` e summary)

```json
{
  "id": "uuid", "planId": "uuid", "planTitle": "…", "name": "…", "status": "ATIVO",
  "startDate": "2026-12-15", "endDate": "2026-12-31", "timezone": "America/Sao_Paulo",
  "weekDays": [
    { "dayOfWeek": "MONDAY", "slots": [
      { "position": 0, "startTime": "19:00", "endTime": "20:30", "crossesMidnight": false,
        "topic": { "id": "uuid", "subject": "…", "title": "…", "block": "PRINCIPAL",
                   "priority": "ALTA", "status": "…", "eligibleForProjection": true } }
    ]}
  ],
  "calendarExceptions": [ … ],
  "warnings": ["END_DATE_IN_PAST"]   // NOVO: lista possivelmente vazia
}
```

Summary (listagem): substitui `availableDaysOfWeek/slotsPerDay/projectionHorizonDays` por `startDate`, `endDate`, `weeklySlotsCount`.

## Check-in / reagendamento (`MissSessionResultView`)

Novos campos: `unplacedCount: int` (Empurrar fila – itens fora do período) e `noSlotAvailable: boolean` (Reabsorver sem slot livre até `endDate`).

## `GET /sessions`

Sem mudança de contrato. Comportamento: **sem efeito colateral** (não projeta mais) e nunca retorna `PENDENTE` após `endDate`.

