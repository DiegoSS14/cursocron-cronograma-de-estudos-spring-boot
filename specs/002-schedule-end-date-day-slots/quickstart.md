# Quickstart de Validação

## Pré-requisitos

- Docker (PostgreSQL / Testcontainers), JDK 25, Maven, Node 22.
- Banco com dados da versão 001 (para validar migração) — opcional.

## Testes automatizados

```powershell
# Back-end (unit + integração com Testcontainers; aplica V4)
cd backend; mvn test

# Front-end
cd frontend; npm run typecheck; npm test
```

Testes-chave esperados:

| Teste | Prova |
|-------|-------|
| `CyclicScheduleEngineTest` | projeção só em `[âncora, endDate]`; slots por dia; tópico inelegível não gera sessão; determinismo |
| `CyclicScheduleValidationTest` | `endDate` < início / > 1 ano; sobreposição; dia sem slots; `sourceDayOfWeek` |
| `PushQueueStrategyTest` / `ReabsorbCircularStrategyTest` | nada além de `endDate`; `unplacedCount`; `noSlotAvailable` |
| `ScheduleEndDateIntegrationTest` | `GET /sessions` 12 meses à frente sem sessões após fim (SC-001); antecipar/estender (SC-002) |
| `V4MigrationIntegrationTest` | cronograma 001 convertido; sessões encerradas idênticas (SC-005) |
| `scheduleSchemas.test.ts` | validações espelhadas no cliente |

## Validação manual (UI)

1. `docker compose up -d`; `cd frontend; npm run dev` → http://localhost:3000/calendar.
2. **US1**: criar cronograma 15/12/2026–31/12/2026 → navegar até fev/2027 → nenhuma sessão após 31/12. Editar fim para 24/12 → sessões 25–31/12 somem; estender para 31/01/2027 → janeiro preenchido.
3. **US2/US3**: segunda = 1 slot (19:00–20:30, Tópico A); sábado = 3 slots; demais vazios → calendário mostra 1 sessão às segundas, 3 aos sábados. Copiar segunda → terça/quarta em uma ação.
4. **Validações**: fim < início; slots sobrepostos; nenhum slot → salvamento bloqueado com mensagem no campo.
5. **Mobile**: DevTools a 360 px → formulário sem rolagem horizontal (SC-006).
6. **US4**: com banco 001, abrir edição de cronograma antigo → dias/horários/tópicos e data fim preenchidos; histórico intacto.

Contrato: [contracts/schedules-api.md](./contracts/schedules-api.md) · Modelo: [data-model.md](./data-model.md)

