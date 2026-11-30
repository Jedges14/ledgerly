# Ledgerly

Invoicing for freelancers and small businesses: a React + TypeScript frontend, a layered
Spring Boot REST API, and PostgreSQL. See [SPEC.md](SPEC.md) for scope and milestones.

**Status:** Sprints 0–3 done (auth, clients, invoices, expenses, receipt extraction). The dashboard
and deployment are next (Sprint 4). Measured test and coverage numbers are in
[RESULTS.md](RESULTS.md).

## Features

- **Accounts:** register and log in with email + password (BCrypt), JWT access tokens, protected
  routes. Token storage trade-offs: [ADR 0001](docs/adr/0001-auth-token-storage.md).
- **Clients:** create, list, edit and delete. Clients that have invoices can't be deleted.
- **Invoices:** line items with automatically calculated subtotal, tax and total (`BigDecimal`,
  scale 2, half-up rounding; computed, not stored). Status lifecycle
  `DRAFT → SENT → PAID / OVERDUE → PAID` enforced by a small state machine (illegal transitions
  return 409). Drafts can be edited or deleted. List filters by status and client with
  pagination. Per-user invoice numbers (`INV-00001`).
- **Expenses:** create, list, edit and delete, filtered by category and date range.
- **Receipt scanning:** upload a JPEG, PNG or PDF receipt (type checked from file content, ≤ 10 MB,
  per-user daily cap). Extraction runs asynchronously behind a provider-agnostic `ReceiptExtractor`
  interface; the frontend polls and opens a **pre-filled expense form the user reviews before
  saving** (never auto-saved). Model output is validated field by field; anything invalid becomes
  `FAILED` with a reason and the user fills the form manually.
  - `FakeReceiptExtractor` (default; used in all tests and CI, no model calls)
  - `OllamaReceiptExtractor`: a **free local open-weight vision model** (default `qwen3-vl:4b`) via
    Ollama with a JSON schema, temperature 0, timeout and retries. No paid API.
  - Evaluation harness on the SROIE receipt dataset: [eval/receipts](eval/receipts/README.md).
- **Data isolation:** every query is scoped to the signed-in user; another user's records return
  404 (covered by integration tests).
- **Errors:** RFC 7807 problem details with per-field validation messages; no stack traces.

## Architecture

```
React SPA ──HTTP/JSON (Bearer JWT)──► Spring Boot API ──JPA/Flyway──► PostgreSQL 16
                                          │
                                          ├──► local file storage (receipt images)
                                          └──► ReceiptExtractor (async): fake, or Ollama (local vision model)
```

Backend packages are organized by feature, layered inside (controller → service → repository),
with DTOs as Java records:

| Package     | Contents                                                                  |
|-------------|---------------------------------------------------------------------------|
| `auth`      | `AuthController`, `AuthService`, `JwtService`, `SecurityConfig`           |
| `user`      | `User` entity and repository                                              |
| `client`    | Clients CRUD                                                              |
| `invoice`   | `Invoice`, `LineItem`, `InvoiceStatus` (state machine), `InvoiceCalculator` |
| `expense`   | Expenses CRUD, seeded categories                                          |
| `receipt`   | Upload, `StorageService`, `ReceiptExtractor` (fake / Ollama), async worker, `ReceiptJsonParser` |
| `common`    | `GlobalExceptionHandler` (problem details), pagination, OpenAPI config    |
| `health`    | `GET /api/v1/health` (API + database status)                              |

### API (all under `/api/v1`, OpenAPI UI at `/swagger-ui`)

```
POST /auth/register   POST /auth/login   GET /auth/me
GET|POST /clients     GET|PUT|DELETE /clients/{id}
GET|POST /invoices    GET|PUT|DELETE /invoices/{id}   POST /invoices/{id}/status
GET|POST /expenses    GET|PUT|DELETE /expenses/{id}   GET /expense-categories
POST /receipts (multipart) → 202   GET /receipts/{id}
GET /health
```

## Repository layout

| Path        | What                                                                        |
|-------------|-----------------------------------------------------------------------------|
| `backend/`  | Spring Boot 4.2, Java 21, Maven wrapper, Spring Security, Flyway, JPA       |
| `frontend/` | React 19, TypeScript, Vite, React Router, TanStack Query, React Hook Form + Zod |
| `eval/`     | Evaluation harnesses (receipt extraction, Sprint 3)                         |
| `docs/`     | Backlog, sprint reviews, architecture decision records                     |

## Prerequisites

- Java 21 JDK (Maven itself is not needed: use the `mvnw` wrapper)
- Node.js 22.12 or newer, with npm
- Docker Desktop (for PostgreSQL and the Testcontainers tests)

## Run locally

1. Copy the env template and set a JWT secret (the API refuses to start without one):

   ```bash
   cp .env.example .env
   # then replace JWT_SECRET with a random value, e.g. the output of: openssl rand -base64 48
   ```

2. Start PostgreSQL 16 (host port **5434**):

   ```bash
   docker compose up -d
   ```

3. Start the API on http://localhost:8080 (it reads `../.env`; Flyway creates the schema):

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

Open http://localhost:5173, create an account, add a client and create an invoice.

### Real receipt extraction (optional, free)

By default receipts are read by `FakeReceiptExtractor`, which returns obviously fake values. To use
a real local model, install [Ollama](https://ollama.com), then:

```bash
ollama pull qwen3-vl:4b          # ~3.3 GB, runs on CPU (slow) or GPU
# in .env:  RECEIPT_EXTRACTOR=ollama
```

Restart the backend. Any Ollama vision model works via `OLLAMA_MODEL`.
The Vite dev server proxies `/api` to the backend. `/status` shows the API health check.

Useful URLs while the backend runs:

- Health: http://localhost:8080/api/v1/health
- OpenAPI UI: http://localhost:8080/swagger-ui
- OpenAPI JSON: http://localhost:8080/v3/api-docs

## Tests and checks

```bash
# Backend: unit + Testcontainers (real Postgres 16) integration tests + JaCoCo report (needs Docker)
cd backend && ./mvnw verify          # report: backend/target/site/jacoco/index.html

# Frontend: Vitest + Testing Library + MSW
cd frontend
npm run lint
npm run format:check
npm run coverage                     # or: npm test
npm run build

# End-to-end (Playwright, Chromium): needs Postgres + the backend running (steps 2–3 above)
cd frontend
npx playwright install chromium      # first time only
npm run e2e                          # starts the Vite dev server itself
```

GitHub Actions (`.github/workflows/ci.yml`) runs four jobs on every push to `main`, `feat/**`,
`fix/**` and on pull requests: backend (`./mvnw verify`), frontend (lint, format, coverage,
build), eval harness unit tests, and end-to-end (backend jar + Postgres service container +
Playwright, with the fake extractor).

## Configuration

| Variable                | Default                                     | Used by        |
|-------------------------|---------------------------------------------|----------------|
| `POSTGRES_DB`           | `ledgerly`                                  | docker compose |
| `POSTGRES_USER`         | `ledgerly`                                  | docker compose |
| `POSTGRES_PASSWORD`     | `ledgerly`                                  | docker compose |
| `POSTGRES_HOST_PORT`    | `5434`                                      | docker compose |
| `DB_URL`                | `jdbc:postgresql://localhost:5434/ledgerly` | backend        |
| `DB_USERNAME`           | `ledgerly`                                  | backend        |
| `DB_PASSWORD`           | `ledgerly`                                  | backend        |
| `SERVER_PORT`           | `8080`                                      | backend        |
| `JWT_SECRET`            | none (required, ≥ 32 characters)            | backend        |
| `JWT_ACCESS_TOKEN_TTL`  | `60m`                                       | backend        |
| `FRONTEND_ORIGIN`       | `http://localhost:5173` (CORS)              | backend        |
| `RECEIPT_EXTRACTOR`     | `fake` (or `ollama`)                        | backend        |
| `RECEIPT_STORAGE_DIR`   | `../data/receipts` (git-ignored)            | backend        |
| `RECEIPT_DAILY_LIMIT`   | `50` uploads per user per UTC day           | backend        |
| `OLLAMA_BASE_URL`       | `http://localhost:11434`                    | backend        |
| `OLLAMA_MODEL`          | `qwen3-vl:4b`                               | backend        |
| `OLLAMA_THINK`          | `false` (model's reasoning mode off)        | backend        |
| `OLLAMA_MAX_IMAGE_DIMENSION` | `1600` px (longest side sent to the model) | backend   |
| `OLLAMA_CONTEXT_LENGTH` | `8192` tokens                               | backend        |
| `VITE_API_PROXY_TARGET` | `http://localhost:8080`                     | frontend (dev) |
| `VITE_API_BASE_URL`     | empty (same origin)                         | frontend build |

The backend reads the repo-root `.env` when started from `backend/`. Never commit `.env`;
only `.env.example` (placeholders) is tracked.

## Notes on versions

SPEC originally named Spring Boot 3 and React 18. The project uses Spring Boot 4.2 because the
3.x line lost free OSS support on 2026-06-30, and React 19 because it is the current major.
TypeScript is pinned to 6.0.x because `typescript-eslint` does not yet support TypeScript 7, and
React Router to 7.x because 8.x requires Node 22.22+.
