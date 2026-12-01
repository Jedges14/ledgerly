# Ledgerly

Invoicing for freelancers and small businesses: a React + TypeScript frontend, a layered
Spring Boot REST API, and PostgreSQL. See [SPEC.md](SPEC.md) for scope and milestones.

**Status:** Sprints 0–4 built (auth, clients, invoices, expenses, receipt extraction, dashboard,
Docker, deploy config). Live demo: _not deployed yet_ (see [Deploy](#deploy-free-tier)).
Measured test, coverage and receipt-accuracy numbers are in [RESULTS.md](RESULTS.md).

![Dashboard](docs/images/dashboard.png)

## Features

- **Dashboard:** revenue (invoices paid this month), outstanding and overdue invoices, expenses
  and net for any month, plus expenses by category as a bar chart with a table view.
- **Accounts:** register and log in with email + password (BCrypt), JWT access tokens, protected
  routes. Token storage trade-offs: [ADR 0001](docs/adr/0001-auth-token-storage.md).
  **Continue with Google** (Firebase Auth popup): the backend verifies the Firebase ID token
  (RS256 against Google's public keys, audience, issuer, `google.com` provider, verified email),
  then signs in, links an existing email account, or creates one. Hidden when Firebase isn't set.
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
  - Evaluation on 100 SROIE receipts with `qwen3-vl:4b`: total 97%, date 95%, vendor 88%, all three
    84% ([RESULTS.md](RESULTS.md), harness in [eval/receipts](eval/receipts/README.md)).
- **AI agent (Agents tab):** chat with an assistant that uses tool calling to read the dashboard,
  invoices, expenses and clients, create clients and draft invoices, and change invoice status, all
  as the signed-in user; every action it takes is listed under its reply. It runs on a **pool of
  free OpenAI-compatible providers** (Groq, Google Gemini, OpenRouter, or local Ollama): requests
  go to the first provider that isn't resting, and if it errors or hits its free-tier rate limit it
  rests for a minute while the next one answers. Per-user daily message cap. Tests use scripted
  models only (no real LLM calls in tests or CI).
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
| `dashboard` | Monthly summary (revenue, outstanding, expenses by category)              |
| `demo`      | Optional demo-account seeder (`DEMO_ENABLED=true`)                        |
| `common`    | `GlobalExceptionHandler` (problem details), pagination, OpenAPI config    |
| `health`    | `GET /api/v1/health` (API + database status)                              |

### API (all under `/api/v1`, OpenAPI UI at `/swagger-ui`)

```
POST /auth/register   POST /auth/login   GET /auth/me
GET|POST /clients     GET|PUT|DELETE /clients/{id}
GET|POST /invoices    GET|PUT|DELETE /invoices/{id}   POST /invoices/{id}/status
GET|POST /expenses    GET|PUT|DELETE /expenses/{id}   GET /expense-categories
POST /receipts (multipart) → 202   GET /receipts/{id}
GET /dashboard/summary?month=yyyy-MM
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

## Run everything in Docker

```bash
cp .env.example .env              # set JWT_SECRET; optionally DEMO_ENABLED=true + DEMO_PASSWORD
docker compose --profile full up --build
```

Frontend: http://localhost:8081 · API: http://localhost:8080. (`docker compose up -d` alone starts
only Postgres, for local development.)

## Deploy (free tier)

Free hosting, no paid services: **Render** (API as a Docker web service + the SPA as a static site,
defined in [`render.yaml`](render.yaml)) and **Neon** (Postgres). Render deploys `main` only after
GitHub Actions CI passes; [`deploy-smoke.yml`](.github/workflows/deploy-smoke.yml) then waits for the
API and runs a Playwright smoke test against the live site.

1. **Neon** (neon.com): create a free project. From the connection details, build
   `DB_URL=jdbc:postgresql://<host>/<database>?sslmode=require` and note the user and password.
2. **Render** (render.com): *New → Blueprint*, pick this repo. When prompted, fill in:
   - `ledgerly-api`: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `DEMO_PASSWORD`, and
     `FRONTEND_ORIGIN` = the static site's URL (e.g. `https://ledgerly-web.onrender.com`).
   - `ledgerly-web`: `VITE_API_BASE_URL` = the API's URL (e.g. `https://ledgerly-api.onrender.com`).
   - Optional, AI agent: any of `GROQ_API_KEY` (console.groq.com), `GEMINI_API_KEY`
     (aistudio.google.com), `OPENROUTER_API_KEY` (openrouter.ai) on `ledgerly-api`. All have free
     tiers; each key you add joins the pool.
   - Optional, Google sign-in: create a Firebase project, enable the Google provider, add the
     static site's host under *Authentication → Settings → Authorized domains*, register a web app,
     then set `VITE_FIREBASE_API_KEY`, `VITE_FIREBASE_AUTH_DOMAIN`, `VITE_FIREBASE_PROJECT_ID`,
     `VITE_FIREBASE_APP_ID` on `ledgerly-web` and `FIREBASE_PROJECT_ID` on `ledgerly-api`.

   `JWT_SECRET` is generated by Render. If a service name is taken, Render adds a suffix: use the
   real URLs it shows.
3. **GitHub** (repo → Settings → Secrets and variables → Actions): variables `LEDGERLY_WEB_URL`,
   `LEDGERLY_API_URL`, `DEMO_EMAIL` (`demo@ledgerly.app`) and secret `DEMO_PASSWORD`.

Free-tier limits: the API sleeps after 15 minutes idle (the first request then takes about a
minute), has 512 MB RAM, and its disk is ephemeral (uploaded receipt *files* don't survive a
restart; extracted data lives in Postgres). The deployed demo uses the **fake receipt extractor**:
the real model needs a GPU and runs locally with Ollama.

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

GitHub Actions (`.github/workflows/ci.yml`) runs five jobs on every push to `main`, `feat/**`,
`fix/**` and on pull requests: backend (`./mvnw verify`), frontend (lint, format, coverage,
build), eval harness unit tests, and end-to-end (backend jar + Postgres service container +
Playwright against a production build, with the fake extractor), plus a job that builds both
Docker images.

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
| `DEMO_ENABLED`          | `false` (seed the demo account on startup)  | backend        |
| `DEMO_EMAIL`            | `demo@ledgerly.app`                         | backend        |
| `DEMO_PASSWORD`         | none (required when the demo is enabled)    | backend        |
| `PORT`                  | used when `SERVER_PORT` is unset (hosting)  | backend        |
| `RECEIPT_EXTRACTOR`     | `fake` (or `ollama`)                        | backend        |
| `RECEIPT_STORAGE_DIR`   | `../data/receipts` (git-ignored)            | backend        |
| `RECEIPT_DAILY_LIMIT`   | `50` uploads per user per UTC day           | backend        |
| `OLLAMA_BASE_URL`       | `http://localhost:11434`                    | backend        |
| `OLLAMA_MODEL`          | `qwen3-vl:4b`                               | backend        |
| `OLLAMA_THINK`          | `false` (model's reasoning mode off)        | backend        |
| `OLLAMA_MAX_IMAGE_DIMENSION` | `1600` px (longest side sent to the model) | backend   |
| `OLLAMA_CONTEXT_LENGTH` | `8192` tokens                               | backend        |
| `GROQ_API_KEY`          | empty (Groq joins the agent pool when set)  | backend        |
| `GEMINI_API_KEY`        | empty (Gemini joins the pool when set)      | backend        |
| `OPENROUTER_API_KEY`    | empty (OpenRouter joins the pool when set)  | backend        |
| `GROQ_MODEL`            | `openai/gpt-oss-120b`                       | backend        |
| `GEMINI_MODEL`          | `gemini-3.5-flash-lite`                     | backend        |
| `OPENROUTER_MODEL`      | `openrouter/free` (a free model with tools) | backend        |
| `AGENT_BASE_URL` / `AGENT_MODEL` / `AGENT_API_KEY` | empty (optional custom provider tried first, e.g. Ollama `http://localhost:11434/v1`) | backend |
| `AGENT_COOLDOWN`        | `60s` (how long a failed provider rests)    | backend        |
| `AGENT_DAILY_LIMIT`     | `40` messages per user per UTC day          | backend        |
| `FIREBASE_PROJECT_ID`   | empty (Google sign-in off)                  | backend        |
| `VITE_FIREBASE_*`       | empty (`API_KEY`, `AUTH_DOMAIN`, `PROJECT_ID`, `APP_ID`; public web config) | frontend build |
| `VITE_API_PROXY_TARGET` | `http://localhost:8080`                     | frontend (dev) |
| `VITE_API_BASE_URL`     | empty (same origin)                         | frontend build |

The backend reads the repo-root `.env` when started from `backend/`. Never commit `.env`;
only `.env.example` (placeholders) is tracked.

## Notes on versions

SPEC originally named Spring Boot 3 and React 18. The project uses Spring Boot 4.2 because the
3.x line lost free OSS support on 2026-06-30, and React 19 because it is the current major.
TypeScript is pinned to 6.0.x because `typescript-eslint` does not yet support TypeScript 7, and
React Router to 7.x because 8.x requires Node 22.22+.
