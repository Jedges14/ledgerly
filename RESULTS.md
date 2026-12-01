# Results

Every number here comes from a command run in this repo. Each entry records the command, the date
and the git commit it was measured on.

## 2026-11-30, commit `c27f8a3` (end of Sprint 4: dashboard, demo seed, Docker, deploy config)

Same environment as the entries below. All jobs green in GitHub Actions on this commit (CI run
46576319481: backend, frontend, eval harness, Docker image build, end-to-end).

| Metric                                   | Command                         | Value |
|------------------------------------------|---------------------------------|-------|
| Backend tests                            | `cd backend && ./mvnw -B verify` | **183** passed (25 classes; 0 failures/errors/skipped) |
| …of which boot the app on real PostgreSQL 16 (Testcontainers) | same | 39 |
| Backend line / branch coverage (JaCoCo)  | same                            | **96.6%** (919/951) / 90.2% (184/204); `dashboard/` 100% |
| Frontend tests                           | `cd frontend && npm run coverage` | **66** passed (12 files) |
| Frontend line / branch coverage (V8)     | same                            | 95.79% / 89.74% |
| End-to-end (Playwright, Chromium)        | `npm run e2e` (CI, production build) | 3 passed; invoice test also passed 6/6 locally with `--repeat-each=6 --workers=3` |
| Deployed-site smoke test                 | `npx playwright test -c playwright.smoke.config.ts` | 1 passed against the local stack (no public deploy yet) |
| Tests run in CI (backend + frontend + e2e) | sum of the above              | **252** |
| REST endpoints                           | `grep -rhoE "@(Get\|Post\|Put\|Delete)Mapping" backend/src/main/java \| wc -l` | **24** |
| Docker images                            | `docker build backend` / `docker build frontend` | backend 557 MB, frontend 102 MB; full stack verified with `docker compose --profile full up` (health, SPA deep links, CORS, demo login, non-root uid 10001) |

## 2026-11-30: receipt extraction accuracy on SROIE (eval commit `7efa3cc`)

Environment: Windows 11, NVIDIA RTX 4060 Laptop GPU (8 GB), Ollama 0.40.19, model `qwen3-vl:4b`
(Q4_K_M, thinking off, images scaled to ≤ 1600 px, `num_ctx` 8192). Backend run with
`RECEIPT_EXTRACTOR=ollama RECEIPT_DAILY_LIMIT=1000 OLLAMA_TIMEOUT=300s ./mvnw spring-boot:run`.

Commands (from `eval/receipts/`):

```bash
python sroie.py --n 100 --seed 42
python evaluate.py --sample data/sample-n100-seed42.json --timeout 300
```

Report: `eval/receipts/results/eval-20261130-094501.json` (git-ignored; per-receipt predictions).
Data: 100 receipts drawn with seed 42 from the 626 annotated receipts in the cleaned SROIE copy
(zzzDavid/ICDAR-2019-SROIE). The model is used zero-shot (no training or tuning on SROIE).

| Metric (n = 100)                         | Value                    |
|------------------------------------------|--------------------------|
| Vendor correct (normalized fuzzy ≥ 0.9)  | **88%**                  |
| Date correct (same calendar date)        | **95%**                  |
| Total correct (exact, 2 decimals)        | **97%**                  |
| All three fields correct                 | **84%**                  |
| Extracted / failed                       | 98 / 2 (empty model answer) |
| Model latency p50 / p95                  | 12.0 s / 43.9 s          |
| End-to-end (upload → result) p50 / p95   | 12.2 s / 44.4 s          |
| Cost per receipt                         | $0 API cost (local model; GPU time only) |

Sanity checks done before recording (CLAUDE.md "too good" rule):
- Borderline vendor matches (0.90–0.97) are OCR or annotation variants (e.g. label "TAII ORING" vs
  model "TAILORING"); the scorer is not over-lenient.
- Vendor misses are mostly the model adding a registration number ("… SDN BHD (8199K)") or giving
  the brand instead of the legal entity ("IKEA Cheras" vs "IKANO HANDEL SDN BHD"); strict scoring
  counts these as wrong, so 88% is conservative.
- Date misses are day/month swaps on ambiguous dates ("06/01/18" read as 1 June, not 6 January).
- The model's self-reported confidence is uninformative: 0.95–1.0 on most wrong answers as well as
  right ones. This supports the human-review step before an expense is saved.
- Caveat: SROIE has been public since 2019 and may appear in the model's pretraining data; this
  cannot be ruled out.

Fixes found while bringing the real model up (each now tested): Spring Boot 4 startup wiring for the
Ollama adapter, `think: false` (one receipt went from ~235 s to ~9 s), and image downscaling (large
scans overflowed the 4K context and returned empty answers).

## 2026-11-30, commit `3fe3394` (end of Sprint 3, final counts)

Same environment as the Sprint 2 entry. Application code is identical to the eval commit `7efa3cc`
(later commits changed docs only).

| Metric                                   | Command                         | Value |
|------------------------------------------|---------------------------------|-------|
| Backend tests                            | `cd backend && ./mvnw -B verify` | **173** passed (22 classes; 0 failures/errors/skipped) |
| …of which boot the app on real PostgreSQL 16 (Testcontainers) | same | 33 |
| Backend line / branch coverage (JaCoCo)  | same                            | **96.4%** (827/858) / 90.3% (168/186) |
| Coverage by package (lines)              | same                            | `invoice/` 98.9% · `expense/` 98.8% · `receipt/` 95.5% |
| Frontend tests                           | `cd frontend && npm run coverage` | **61** passed (11 files) |
| Frontend line / branch coverage (V8)     | same                            | 96.27% / 89.72% |
| End-to-end (Playwright, Chromium)        | `npm run e2e`                   | 3 passed (last run on `7b642bf`, same UI code; CI runs them on every push) |
| REST endpoints                           | `grep -rhoE "@(Get\|Post\|Put\|Delete)Mapping" backend/src/main/java \| wc -l` | **23** |

## 2026-11-29, commit `efe30a7` (end of Sprint 3)

Same environment as below.

### Backend

Command: `cd backend && ./mvnw -B verify` (counts from `target/surefire-reports`, coverage from
`target/site/jacoco/jacoco.csv`).

| Metric                         | Value                                                   |
|--------------------------------|---------------------------------------------------------|
| Test classes / tests           | 20 / **167** (0 failures, 0 errors, 0 skipped)          |
| Integration tests (real PostgreSQL 16 via Testcontainers) | 32 of the 167            |
| Line coverage, whole backend   | **95.7%** (795 / 831)                                   |
| Branch coverage, whole backend | 90.7% (165 / 182)                                       |
| Line coverage by package       | `invoice/` 98.9% · `expense/` 98.8% · `receipt/` 93.7%  |

No test calls a real model: receipt tests use `FakeReceiptExtractor`, and the Ollama adapter is
tested against a mocked HTTP server.

### Frontend

Command: `cd frontend && npm run coverage`

| Metric        | Value                         |
|---------------|-------------------------------|
| Test files / tests | 11 / **61** passed       |
| Line coverage | 96.27% · branch 89.72%        |

### End-to-end

Command: `cd frontend && npm run e2e` (Playwright 1.65.1, Chromium; backend with the fake extractor).
Run on commit `7b642bf`, which has the same application code as `efe30a7` (later commits changed
only docs and the eval harness).

| Test                                                  | Result |
|-------------------------------------------------------|--------|
| register → create client → reload                     | passed |
| create invoice → mark Sent → mark Paid                | passed |
| scan receipt → review pre-filled expense → save       | passed |

### API size

Command: `grep -rhoE "@(Get|Post|Put|Delete)Mapping" backend/src/main/java | wc -l` → **23 REST
endpoints** (auth 3, clients 5, invoices 6, expenses 5 + categories 1, receipts 2, health 1).

### Receipt extraction accuracy (SROIE)

Not measured at this commit; see the 2026-11-30 SROIE entry at the top of this file.

## 2026-11-29, commit `4cffb85` (end of Sprint 2)

Environment: Windows 11, Java 21.0.5 (Temurin), Node 22.16, Docker Desktop (Postgres 16 via
Testcontainers). The same suites also pass in GitHub Actions (ubuntu-latest).

### Backend: tests and coverage

Command:

```bash
cd backend && ./mvnw -B verify
```

Counts read from `backend/target/surefire-reports/TEST-*.xml`; coverage from
`backend/target/site/jacoco/jacoco.csv` (JaCoCo 0.8.16).

| Metric                         | Value                                    |
|--------------------------------|------------------------------------------|
| Test classes                   | 12                                       |
| Tests                          | 93 (0 failures, 0 errors, 0 skipped)     |
| Line coverage, whole backend   | 97.3% (404 / 415 lines)                  |
| Branch coverage, whole backend | 98.0% (49 / 50 branches)                 |
| Line coverage, `invoice/` (incl. `dto`) | 98.9% (175 / 177 lines); SPEC target ≥ 90% |
| Branch coverage, `invoice/`    | 96.7% (29 / 30 branches)                 |

Of the 93 tests, 22 are integration tests that boot the full app against a real PostgreSQL 16
container (`*IntegrationTest`); the rest are unit tests.

Why coverage is this high: the backend is small (415 executable lines) and the integration tests
drive every endpoint end to end. It is below the 99% level CLAUDE.md treats as suspicious, and the
11 uncovered lines are real gaps: the `main` method (2), the concurrent-duplicate-registration
fallback in `AuthService` (2), parts of `GlobalExceptionHandler` such as the generic 500 handler (4),
and JPA no-arg constructors (3).

### Frontend: unit/component tests and coverage

Command:

```bash
cd frontend && npm run coverage   # vitest run --coverage (V8)
```

| Metric          | Value                             |
|-----------------|-----------------------------------|
| Test files      | 8                                 |
| Tests           | 48 passed                         |
| Line coverage   | 97.44% (`All files`, `src/**`, excluding `main.tsx` and test helpers) |
| Branch coverage | 89.12%                            |

### End-to-end

Command (with Postgres from `docker compose up -d` and the backend from `./mvnw spring-boot:run`):

```bash
cd frontend && npm run e2e        # Playwright 1.65.1, Chromium
```

| Test                                         | Result |
|----------------------------------------------|--------|
| register → create client → reload            | passed |
| create invoice → mark Sent → mark Paid       | passed |

### API size

Command:

```bash
grep -rhoE "@(Get|Post|Put|Delete)Mapping" backend/src/main/java | wc -l
```

Result: **15 REST endpoints** (3 auth, 5 clients, 6 invoices, 1 health).
