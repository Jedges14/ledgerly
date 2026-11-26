# Ledgerly

Invoice and expense tracking for freelancers and small businesses: a React + TypeScript frontend,
a layered Spring Boot API and PostgreSQL. Receipt parsing with an LLM comes in a later sprint.
See [SPEC.md](SPEC.md) for scope and milestones, and [docs/backlog.md](docs/backlog.md) for the
next sprint's stories.

**Status:** Sprint 0 (foundation). The app currently shows the API health check.

## Repository layout

| Path        | What                                                                   |
|-------------|------------------------------------------------------------------------|
| `backend/`  | Spring Boot 4.2, Java 21, Maven wrapper, Flyway, JPA, springdoc-openapi |
| `frontend/` | React 19, TypeScript, Vite, ESLint, Prettier, Vitest                    |
| `eval/`     | Evaluation harnesses (receipt extraction, Sprint 3)                     |
| `docs/`     | Backlog, sprint reviews, decision records                               |

## Prerequisites

- Java 21 JDK (Maven itself is not needed: use the `mvnw` wrapper)
- Node.js 22.12 or newer, with npm
- Docker Desktop (for PostgreSQL and the Testcontainers tests)

## Run locally

1. Optional: copy the env template. The defaults already match `docker-compose.yml`, so this is
   only needed to change ports or credentials.

   ```bash
   cp .env.example .env
   ```

2. Start PostgreSQL 16 (host port **5434**):

   ```bash
   docker compose up -d
   ```

3. Start the API on http://localhost:8080:

   ```bash
   cd backend
   ./mvnw spring-boot:run        # Windows PowerShell: .\mvnw spring-boot:run
   ```

4. In another terminal, start the frontend on http://localhost:5173:

   ```bash
   cd frontend
   npm install
   npm run dev
   ```

Open http://localhost:5173. The page calls `GET /api/v1/health` (the Vite dev server proxies
`/api` to the backend) and shows the API and database status.

Useful URLs while the backend runs:

- Health: http://localhost:8080/api/v1/health
- OpenAPI UI: http://localhost:8080/swagger-ui
- OpenAPI JSON: http://localhost:8080/v3/api-docs

To point the dev proxy at a different backend, set `VITE_API_PROXY_TARGET` (default
`http://localhost:8080`) before `npm run dev`.

## Tests and checks

```bash
# Backend: unit + WebMvc + Testcontainers integration tests (needs Docker) + JaCoCo report
cd backend && ./mvnw verify          # report: backend/target/site/jacoco/index.html

# Frontend
cd frontend
npm run lint
npm run format:check
npm test                             # or: npm run coverage
npm run build
```

GitHub Actions (`.github/workflows/ci.yml`) runs the same checks for both apps on every push to
`main` and every pull request.

## Configuration

| Variable              | Default                                       | Used by        |
|-----------------------|-----------------------------------------------|----------------|
| `POSTGRES_DB`         | `ledgerly`                                    | docker compose |
| `POSTGRES_USER`       | `ledgerly`                                    | docker compose |
| `POSTGRES_PASSWORD`   | `ledgerly`                                    | docker compose |
| `POSTGRES_HOST_PORT`  | `5434`                                        | docker compose |
| `DB_URL`              | `jdbc:postgresql://localhost:5434/ledgerly`   | backend        |
| `DB_USERNAME`         | `ledgerly`                                    | backend        |
| `DB_PASSWORD`         | `ledgerly`                                    | backend        |
| `SERVER_PORT`         | `8080`                                        | backend        |
| `VITE_API_PROXY_TARGET` | `http://localhost:8080`                     | frontend (dev) |

The backend also reads the repo-root `.env` when started from `backend/`. Never commit `.env`;
only `.env.example` (placeholders) is tracked.

## Notes on versions

SPEC originally named Spring Boot 3 and React 18. The project uses Spring Boot 4.2 because the
3.x line lost free OSS support on 2026-06-30, and React 19 because it is the current major.
TypeScript is pinned to 6.0.x because `typescript-eslint` does not yet support TypeScript 7.
