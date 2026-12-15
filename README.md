# CursoCron — Planejamento e Acompanhamento de Estudos Pareto 80/20

Aplicação web responsiva **mobile-first** (PWA) para organização e execução diária de estudos para concursos públicos utilizando a metodologia **Pareto 80/20**, com separação estrita entre **Bloco Principal (80/20)** e **Bloco Secundário (Baixo Risco / Consulta Pontual)**, múltiplos cronogramas cíclicos simultâneos, histórico imutável append-only (protegido por trigger PostgreSQL), 3 estratégias determinísticas de reagendamento e 4 KPIs determinísticos.

## Arquitetura do Monorepo

- `backend/` — API REST em **Java 25 + Spring Boot 3.5+** (Maven), modularizada em `domain` (Java puro, sem imports de Spring/JPA), `application`, `infrastructure` e `interfaces`, com **PostgreSQL 16** e migrações **Flyway** (`V1..V3`).
- `frontend/` — Aplicação **Next.js 15 (App Router)** + **TypeScript (strict)** + **Tailwind CSS** + **Zod** + **Lucide React** + PWA (`manifest.ts`), com proxy `/api/v1/*` para o back-end.
- `docker-compose.yml` — Orquestração reproduzível de `postgres:16-alpine`, `backend` (`:8080`) e `frontend` (`:3000`).

## Execução com Docker Compose (Recomendado)

```powershell
# PowerShell (Windows) — em bash/macOS/Linux use: cp .env.example .env
Copy-Item .env.example .env

# Construir imagens e subir PostgreSQL 16 + API + Front-end
docker compose up --build -d

# Verificar containers saudáveis
docker compose ps
```

**Endpoints disponíveis**:

- Front-end Web / PWA: `http://localhost:3000` (rotas `/`, `/plans`, `/calendar`, `/history`)
- Manifest PWA: `http://localhost:3000/manifest.webmanifest`
- Back-end API REST: `http://localhost:8080/api/v1` (e via proxy em `http://localhost:3000/api/v1`)
- Healthcheck Actuator: `http://localhost:8080/actuator/health` → `{"status":"UP"}`

Para encerrar os containers (preservando dados) ou limpar containers e volumes:

```powershell
docker compose down      # preserva volume cursocron_pgdata
docker compose down -v   # remove containers e volume de dados
```

## Desenvolvimento Local

### Pré-requisitos

- **JDK 25** e **Maven 3.9+** (`JAVA_HOME` apontando para o JDK 25)
- **Node.js 22+** e **npm 10+**
- **Docker** ativo (para PostgreSQL 16 e testes de integração com Testcontainers)

### Subir serviços localmente

```powershell
# 1. Subir apenas o PostgreSQL 16
docker compose up -d postgres

# 2. Rodar o back-end (aplica migrações Flyway V1..V3 automaticamente)
cd backend
mvn spring-boot:run

# 3. Em outro terminal, rodar o front-end Next.js
cd frontend
npm install
npm run dev
```

## Suíte de Validação e Testes

### Back-end (Domínio, Fronteira, Contrato `AI_GENERATED` e Integração PostgreSQL 16)

```powershell
cd backend

# Teste de fronteira arquitetural (domínio puro sem Spring/JPA e sem acoplamento a PlanOrigin)
mvn test -Dtest=DomainBoundaryTest

# Teste de contrato de desacoplamento da origem (MANUAL e AI_GENERATED / SC-006)
mvn test -Dtest=PlanOriginDecouplingContractTest

# Suíte completa (unitários determinísticos + contrato + fronteira + integração Testcontainers PostgreSQL 16 + empacotamento)
mvn verify
```

### Front-end (Vitest, ESLint, TypeScript e Build de Produção)

```powershell
cd frontend
npm test
npm run lint
npx tsc --noEmit
npm run build
```
