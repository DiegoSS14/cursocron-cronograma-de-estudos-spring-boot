# CursoCron — Planejamento e Acompanhamento de Estudos Pareto 80/20

Aplicação web responsiva **mobile-first** para organização e execução diária de estudos para concursos públicos utilizando a metodologia **Pareto 80/20**, com separação explícita entre **Bloco Principal (80/20)** e **Bloco Secundário (Baixo Risco / Consulta Pontual)**, múltiplos cronogramas cíclicos, histórico imutável append-only e KPIs determinísticos.

## Arquitetura do Monorepo

- `backend/` — API REST em **Java 25 + Spring Boot 3.5+** (Maven), separada em `domain`, `application`, `infrastructure` e `interfaces`, com **PostgreSQL 16** e migrações **Flyway**.
- `frontend/` — Aplicação **Next.js 15 (App Router)** + **TypeScript (strict)** + **Tailwind CSS** + PWA básico (`manifest.ts`).
- `docker-compose.yml` — Orquestração local de `postgres:16-alpine`, `backend` (`:8080`) e `frontend` (`:3000`).

## Execução com Docker Compose

```bash
cp .env.example .env
docker compose up --build
```

- Front-end: http://localhost:3000
- Back-end API: http://localhost:8080/api/v1
- Healthcheck: http://localhost:8080/actuator/health

## Desenvolvimento Local

### Back-end (Java 25 + Maven)

```bash
cd backend
mvn test
mvn spring-boot:run
```

### Front-end (Node.js 22+ + npm)

```bash
cd frontend
npm install
npm run dev
```

### Validações

```bash
cd backend && mvn test-compile && mvn test
cd frontend && npm run lint && npx tsc --noEmit && npm run build
```
