# Results

Every number here comes from a command run in this repo. Each entry records the command, the date
and the git commit it was measured on.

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
