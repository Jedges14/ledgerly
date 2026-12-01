# SPEC: Small-Business Invoice & Expense App

Resume version: **Software Engineering Intern (Full Stack)** · Working name: **Ledgerly** (rename freely) · Repo: `ledgerly`

## 1. Goal

A deployed full-stack web app where a freelancer or small-business owner can create and send invoices, track expenses, upload receipts that an LLM reads automatically (vendor, date, total), and see a simple dashboard. It's built the way a professional team builds software: typed frontend, layered Java backend, migrations, tests at every level, CI/CD, containerized and deployed, and planned in sprints with issues and pull requests.

It maps directly to the posting: frontend + backend, Git and CI tooling, object-oriented design, Agile/SDLC, AI tools applied to a real problem, and working with designers/developers on API architecture.

### Resume bullets this project must support

- Built a REST API with [N] endpoints for invoices, expenses and JWT authentication, backed by PostgreSQL.
- Added LLM-powered receipt parsing that extracts vendor, amount and date from uploaded images, with [x]% field accuracy on [N] test receipts.
- Wrote [N] unit and integration tests ([x]% coverage); GitHub Actions runs them and builds a Docker image on every pull request; deployed to [host].
- Planned work in two-week sprints with [teammate] using GitHub Issues and pull-request code review.

## 2. Scope

### MVP (must ship before applying)
1. Sign up / log in / log out (email + password, JWT).
2. Clients: create, list, edit, delete.
3. Invoices: create with line items, auto-calculated subtotal/tax/total, status (Draft → Sent → Paid → Overdue), list with filters, view, edit while Draft.
4. Expenses: create manually, list, filter by category and date, edit, delete.
5. Receipt upload → LLM extraction → pre-filled expense form the user confirms or edits (human-in-the-loop, never auto-saved).
6. Dashboard: revenue this month, outstanding invoices, expenses by category (chart).
7. Deployed at a public URL with a seeded demo account.

### V1 (after MVP)
- Invoice PDF generation and an "email invoice" action (mail-sending service in sandbox/test mode).
- Overdue detection via a scheduled job.
- Expense auto-categorization suggestion (can reuse the taxonomy idea from the Transaction Categorizer project).
- CSV export.
- Audit log of invoice status changes.

### Non-goals
Real payments, multi-currency, multi-user organizations/roles, bank connections, mobile app.

## 3. Tech stack

| Layer | Choice | Why |
|-------|--------|-----|
| Frontend | React 19 + TypeScript + Vite, React Router, TanStack Query, React Hook Form + Zod, Tailwind CSS (or a component library such as shadcn/ui), Recharts | Industry-standard typed SPA |
| Backend | Java 21 + Spring Boot 4.2 (Web, Data JPA, Validation, Security), Flyway migrations, springdoc-openapi | Layered OO design; Java/Spring is common in enterprise and fintech backends |
| Database | PostgreSQL 16 | |
| File storage | S3-compatible object storage (AWS S3 or Cloudflare R2), local filesystem in dev | |
| LLM | Provider-agnostic `ReceiptExtractor` interface; one implementation calls a hosted vision-capable model with a JSON schema for output (check current model names and pricing) | |
| Testing | JUnit 5, Mockito, Spring Boot Test + **Testcontainers** (real Postgres), Vitest + React Testing Library, MSW for API mocks, **Playwright** for end-to-end tests | |
| Quality | Spotless/Checkstyle (Java), ESLint + Prettier (TS), JaCoCo coverage, Dependabot | |
| CI/CD | GitHub Actions: build, test, coverage report, Docker build on every PR; deploy on merge to `main` | |
| Deploy | Docker images; backend + Postgres on Render, Railway or Fly.io; frontend on Vercel or Netlify (check current free tiers) | |

> **Version note (2026-11-26):** originally Spring Boot 3 + React 18. Changed to Spring Boot 4.2 + React 19 with the owner's approval: Spring Boot 3.5 (the last 3.x line) lost free OSS support on 2026-06-30, and React 19 is the current major that Vite scaffolds.

## 4. Architecture

```
React SPA ──HTTPS/JSON──► Spring Boot API ──JPA──► PostgreSQL
                              │
                              ├──► Object storage (receipt images)
                              └──► LLM API (receipt extraction, async)
```

Backend packages (by feature, layered inside):
```
com.ledgerly
  auth/      (AuthController, JwtService, SecurityConfig, UserDetailsServiceImpl)
  user/      (User entity, UserRepository)
  client/    (ClientController, ClientService, ClientRepository, Client, dto/)
  invoice/   (InvoiceController, InvoiceService, InvoiceRepository, Invoice, LineItem, InvoiceStatus, InvoiceCalculator, dto/)
  expense/   (ExpenseController, ExpenseService, Expense, Category, dto/)
  receipt/   (ReceiptController, ReceiptService, ReceiptExtractor (interface), LlmReceiptExtractor, StorageService)
  dashboard/ (DashboardController, DashboardService)
  common/    (GlobalExceptionHandler, ApiError, pagination, Money utils)
```

Design rules:
- Controllers are thin; business logic lives in services; entities never leave the API (DTOs as Java records).
- Money uses `BigDecimal` with scale 2 and HALF_UP rounding, never `double`. `InvoiceCalculator` is a pure class with heavy unit tests.
- An invoice status change goes through one method that enforces allowed transitions (a small state machine). Tests cover every illegal transition.
- Every query is scoped to the authenticated user's id; an integration test proves user A can't read user B's data.
- Consistent error format (RFC 7807 problem details).

## 5. Data model (Flyway V1__init.sql)

```
users(id, email UNIQUE, password_hash, business_name, created_at)
clients(id, user_id FK, name, email, address, created_at)
invoices(id, user_id FK, client_id FK, number, issue_date, due_date, status, tax_rate, notes, created_at, updated_at)
  UNIQUE(user_id, number)
invoice_line_items(id, invoice_id FK ON DELETE CASCADE, description, quantity, unit_price, position)
expense_categories(id, name)  -- seeded
expenses(id, user_id FK, category_id FK, vendor, amount, expense_date, notes, receipt_id FK NULL, created_at)
receipts(id, user_id FK, storage_key, content_type, status [PENDING|EXTRACTED|FAILED], extracted_json JSONB, model, latency_ms, created_at)
  -- implemented (2026-11-29) with typed columns extracted_vendor/date/total/currency/confidence + raw_output TEXT
  -- instead of extracted_json JSONB: simpler, type-checked, and avoids Hibernate JSON mapping with Jackson 3
```
Totals are computed, not stored (or stored and verified by tests, but pick one and document it).

## 6. API (v1, all under /api/v1, documented with OpenAPI at /swagger-ui)

```
POST   /auth/register        POST /auth/login          GET /auth/me
GET    /clients              POST /clients             GET|PUT|DELETE /clients/{id}
GET    /invoices?status=&clientId=&page=   POST /invoices   GET|PUT|DELETE /invoices/{id}
POST   /invoices/{id}/status  {status}
GET    /expenses?categoryId=&from=&to=&page=  POST /expenses  GET|PUT|DELETE /expenses/{id}
POST   /receipts  (multipart)  → 202 {id, status:PENDING}
GET    /receipts/{id}          → {status, extracted:{vendor,date,total,currency,confidence}}
GET    /dashboard/summary?month=
GET    /expense-categories
```

## 7. Receipt extraction (the AI feature)

- Upload → validate type/size (JPEG/PNG/PDF, ≤10 MB) → store → create a `PENDING` receipt → extract asynchronously (`@Async` or a simple job table) → `EXTRACTED`/`FAILED`. The frontend polls `GET /receipts/{id}` and pre-fills the expense form.
- The prompt asks for strict JSON matching a schema: `vendor`, `date` (ISO), `total` (decimal string), `currency`, `confidence` (0–1). Validate server-side; anything invalid becomes `FAILED` with a reason, and the user just fills the form manually.
- Timeouts, 2 retries with backoff, and a per-user daily cap to control cost.
- **Evaluation harness** (`eval/receipts/`, a small Python or Java CLI): run the extractor over the **SROIE** receipt dataset's test split (receipts annotated with company, date, address, total). Download it with a script; check its license and **don't commit images**. Report exact-match field accuracy for vendor (normalized, fuzzy ≥0.9), date and total, plus p50/p95 latency and cost per receipt, in RESULTS.md. This produces the "[x]% field accuracy on [N] test receipts" bullet.

## 8. Agile process (real, not cosmetic)

- GitHub Projects board with columns Backlog / Sprint / In Progress / In Review / Done.
- Issues written as user stories with acceptance criteria (Claude Code can draft them from §2; Jedges edits).
- Two-week sprints with a milestone per sprint and a 5-line sprint review in `docs/sprints/`.
- `main` is protected: PRs only, CI must pass, at least 1 review. Ideally the reviewer is a classmate collaborator; otherwise Jedges self-reviews with a checklist, and the resume says "solo" rather than claiming a team.
- PR template: what/why, screenshots, test evidence, checklist.
- ⚠️ Only keep the "with [teammate]" resume phrasing if a teammate actually participates.

## 9. Milestones (each ends with a merged PR and green CI)

**Sprint 0, Foundation (3 days).** Monorepo (`/frontend`, `/backend`, `/eval`, `/docs`), docker-compose (Postgres), Spring Boot skeleton with health endpoint + Flyway, Vite React TS skeleton, CI workflow for both, branch protection, project board, issues for Sprint 1.
✅ `docker compose up` + `./mvnw spring-boot:run` + `npm run dev` shows a page that calls `/api/v1/health`; CI green.

**Sprint 1, Auth + Clients (4–5 days).** Register/login with JWT (BCrypt passwords, short-lived access token; use an httpOnly cookie or carefully handled storage, and document the trade-off), protected routes, Clients CRUD end to end.
✅ Testcontainers integration tests for auth and data isolation; Vitest tests for forms; one Playwright test: register → create client.

**Sprint 2, Invoices (5 days).** Invoice CRUD, line items, `InvoiceCalculator`, status state machine, list filters + pagination, invoice detail page.
✅ ≥90% line coverage on `invoice/`; tests for every illegal status transition; Playwright: create invoice → mark Sent → mark Paid.

**Sprint 3, Expenses + Receipts AI (5 days).** Expense CRUD, categories, file upload + storage, async extraction, pre-filled confirm form, receipt eval harness on SROIE.
✅ Extractor behind an interface with a fake implementation for tests (no paid calls in CI); eval results in RESULTS.md.

**Sprint 4, Dashboard + Deploy = MVP (4 days).** Dashboard summary + chart, seed script with a demo account, Dockerfiles (multi-stage), deploy pipeline on merge to `main`, environment secrets, README with screenshots and an architecture diagram.
✅ Public URL works; demo login in the README; Playwright smoke test runs against the deployed URL after deploy. → **Apply now.**

**Sprint 5+, V1 features.** PDF invoices, email sending in test mode, overdue job, CSV export, audit log, accessibility pass (keyboard navigation, labels), Lighthouse score in RESULTS.md.

## 10. Security checklist (verify before deploy)

Passwords hashed with BCrypt · JWT secret from env, never committed · CORS restricted to the frontend origin · input validation on every DTO (`@Valid`) · per-user authorization on every query · file-upload type/size checks, and uploads never served from the API origin as HTML · rate limit on login and receipt upload · dependency scanning via Dependabot · no stack traces in API error responses.

## 11. Rules for Claude Code

- Follow the package layout and layering in §4. Ask before adding a new framework.
- Money is always `BigDecimal`. Flag any `double` used for money as a bug.
- Every new endpoint ships with: DTO validation, a service unit test, a controller/integration test, and an OpenAPI description.
- No real LLM calls in tests or CI; use `FakeReceiptExtractor`.
- Work through GitHub issues: reference the issue number in branch names (`feat/12-invoice-status`) and PR titles.
- Don't claim coverage or test counts anywhere until JaCoCo/Vitest reports produce them; copy the numbers into RESULTS.md with the commit hash.

## 12. Kickoff prompt

> Read SPEC.md and CLAUDE.md. We're building Ledgerly. Do Sprint 0 only: a monorepo with `/backend` (Spring Boot 4.2, Java 21, Maven wrapper, Web/JPA/Validation/Flyway/Actuator, Postgres driver, Testcontainers), `/frontend` (Vite + React + TypeScript, ESLint, Prettier, Vitest), `docker-compose.yml` for Postgres 16, a `/api/v1/health` endpoint the frontend calls and displays, and a GitHub Actions workflow that builds and tests both apps. Then draft GitHub issues (as markdown in `docs/backlog.md`) for Sprint 1 as user stories with acceptance criteria. Stop and summarize.
