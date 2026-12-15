# Quickstart & Validation Guide: CursoCron MVP

**Feature Branch**: `001-pareto-study-mvp`
**Date**: 2026-12-15
**Related Docs**: [spec.md](./spec.md) | [plan.md](./plan.md) | [data-model.md](./data-model.md) | [openapi.yaml](./contracts/openapi.yaml) | [domain-ports.md](./contracts/domain-ports.md)

Este guia descreve como subir o ambiente completo do CursoCron (PostgreSQL + Back-end Java 25/Spring Boot 3 + Front-end Next.js) e como validar de ponta a ponta todos os critérios de aceite e portões constitucionais após a implementação.

---

## 1. Pré-requisitos

- **Execução completa via containers (recomendado)**:
  - Docker Desktop / Docker Engine `24+` com Docker Compose v2 (`docker compose version`)
- **Execução local para desenvolvimento rápido (opcional)**:
  - JDK 25 (`java -version`) e Maven `3.9+` (`mvn -version`)
  - Node.js `22+` (`node -v`) e npm `10+`
  - Docker ativo para o banco PostgreSQL e testes de integração com Testcontainers

---

## 2. Subindo o Ambiente

### Opção A — Stack Completa via Docker Compose (Reproduzível)

```powershell
# 1. Na raiz do repositório, criar o arquivo de ambiente local a partir do modelo
Copy-Item .env.example .env

# 2. Construir e subir PostgreSQL 16 (com Flyway no startup do back-end), API e Front-end
docker compose up --build -d

# 3. Verificar saúde dos serviços
docker compose ps
```

**Endpoints esperados após inicialização**:
- Front-end Web / PWA: `http://localhost:3000`
- Back-end API REST: `http://localhost:8080/api/v1`
- Healthcheck do Back-end: `http://localhost:8080/actuator/health` -> `{"status":"UP"}`
- Manifest PWA: `http://localhost:3000/manifest.webmanifest` -> `200 OK`

### Opção B — Desenvolvimento Local (Postgres no Docker + Java/Next.js locais)

```powershell
# Terminal 1: subir apenas PostgreSQL
docker compose up -d postgres

# Terminal 2: rodar Back-end (executa migrações Flyway V1..V3 automaticamente)
cd backend
mvn spring-boot:run

# Terminal 3: rodar Front-end Next.js (App Router)
cd frontend
npm install
npm run dev
```

---

## 3. Validação Automatizada (Portões de Qualidade da Constituição)

### 3.1 Testes Unitários Determinísticos de Domínio (`Princípios III e IV`)
Valida `CyclicScheduleEngine`, as 3 estratégias (`PUSH_QUEUE`, `REABSORB_CIRCULAR`, `KEEP_AS_IS`), detecção de conflitos, virada de meia-noite e `ParetoKpiCalculator` (incluindo `0` questões, `Meta Total = 0` e teto individual `min(realizadas_i, meta_i)`):

```powershell
cd backend
mvn test -Dtest="*Test" -Dgroups=unit
```

### 3.2 Teste de Contrato de Desacoplamento (`Princípio I` / `SC-006`)
Prova que um `StudyPlanDraft` com `origin = PlanOrigin.AI_GENERATED` ingerido diretamente via `PlanIngestionService` executa integralmente no motor de cronograma cíclico, na Tela do Dia, no check-in e no cálculo de KPIs sem nenhuma dependência da UI manual:

```powershell
cd backend
mvn test -Dtest=PlanOriginDecouplingContractTest
```

### 3.3 Testes de Integração com PostgreSQL Real (Testcontainers + Flyway + Trigger de Imutabilidade)
Valida persistência real, constraints SQL, bloqueio físico `UPDATE`/`DELETE` na tabela `study_execution_logs`, proteção de histórico `409 Conflict` e todos os endpoints de `contracts/openapi.yaml`:

```powershell
cd backend
mvn verify
```

### 3.4 Testes de Front-end e Build de Produção

```powershell
cd frontend
npm test
npm run build
```

---

## 4. Roteiro de Validação End-to-End (Critérios de Aceite)

Execute os cenários abaixo em viewport mobile (`375×812`, DevTools ou smartphone na rede local) e desktop (`1280×800`) para validar `US1` a `US6` e `SC-001` a `SC-006`:

1. **Plano Manual e Hierarquia Pareto 80/20 (`US1`, `SC-001`, `SC-005`)**:
   - Em `/plans`, criar plano informando título e concurso/banca alvo -> confirmar status `ATIVO` e origem `MANUAL`.
   - Cadastrar tópicos no Bloco `PRINCIPAL` e no Bloco `BAIXO_RISCO` (definindo Matéria, Assunto, Prioridade, Ação Recomendada e Meta de Questões).
   - Verificar que `PRINCIPAL` aparece no topo com destaque visual primário e `BAIXO_RISCO` ("Baixo Risco / Consulta Pontual") aparece abaixo em seção visualmente discreta, sem somar metas aos KPIs padrão.
   - Tentar excluir um tópico sem histórico (deve remover); após registrar 1 execução, tentar excluir novamente (API retorna `409 Conflict` e UI oferece arquivamento preservando o histórico).

2. **Múltiplos Cronogramas Cíclicos e Eventos com Período (`US2`)**:
   - Em `/calendar`, criar dois cronogramas ativos (ex.: `Turno Manhã` e `Turno Noite`), configurando dias disponíveis, exceção de folga, slots por dia e horários (`início` e `fim`, testando também um horário que cruza meia-noite como `23:00`–`00:30`).
   - Ajustar o período de um evento futuro específico para colidir com o outro cronograma -> validar que ambos os eventos permanecem intactos com destaque visual claro de conflito de horário (`hasTimeConflict = true`).
   - Reordenar slots do primeiro cronograma -> confirmar que apenas sessões futuras `PENDENTE` daquele cronograma mudam, preservando sessões passadas e o segundo cronograma.

3. **Tela do Dia, KPIs Determinísticos e Check-in Rápido (`US3`, `US4`, `SC-002`, `SC-003`)**:
   - Abrir `/` em viewport mobile (`375×812`).
   - Confirmar exibição imediata dos 4 KPIs no recorte padrão `PRINCIPAL` (sem `NaN` quando zerado) e os eventos do dia em ordem cronológica de horário.
   - Concluir um evento informando `30` questões e `24` acertos (período já pré-preenchido) -> validar gravação em `study_execution_logs`, atualização imediata de `Questões Realizadas`, `Progresso Geral (%)`, `Média de Acertos (%)` e transição do tópico para `EM_ANDAMENTO` em `<= 3` toques.
   - Concluir outro evento com `0` questões e `0` acertos (teoria/revisão) -> confirmar que a taxa de acertos anterior permanece intacta sem divisão por zero.
   - Tentar informar `acertos > questões feitas` ou `fim <= início` -> confirmar bloqueio imediato com mensagem de validação.
   - Marcar um tópico como `DOMINADO` no check-in -> confirmar remoção automática das projeções futuras pendentes do ciclo (`FR-008`).

4. **Tratamento de Dia Não Concluído com as 3 Estratégias (`US5`, `SC-004`)**:
   - Sobre sessões `PENDENTE` (inclusive pendências de datas anteriores listadas em ordem cronológica — `FR-019`), testar cada estratégia:
     - `Empurrar fila (+1 dia)`: verificar registro `NAO_CONCLUIDO` no histórico e deslocamento em cascata das sessões `PENDENTE` apenas daquele cronograma, pulando dias de folga configurados.
     - `Reabsorver no ciclo (Fila Circular)`: verificar registro `NAO_CONCLUIDO` no histórico e reinserção no próximo slot livre ou ao final da volta atual sem alterar datas já atribuídas na volta corrente.
     - `Manter como está`: verificar registro `NAO_CONCLUIDO` no histórico sem alteração em nenhuma sessão futura.
   - Confirmar em `/history` que 100% dos registros anteriores permaneceram imutáveis após todas as operações.

5. **Consulta Pontual de Baixo Risco e Alternância Consolidado (`US6`, `SC-003`)**:
   - Em `/plans`, na seção `BAIXO_RISCO`, registrar consulta pontual com data/hora, `20` questões e `15` acertos.
   - Voltar para `/` e confirmar que os KPIs no recorte padrão `PRINCIPAL` permanecem inalterados.
   - Ativar o toggle `Consolidado` -> confirmar recálculo imediato somando `PRINCIPAL` + `BAIXO_RISCO` com indicador visual explícito do modo ativo.
   - Verificar instalabilidade PWA básica no DevTools (`Application -> Manifest`: nome, ícones e `display: standalone` válidos sem erros).

