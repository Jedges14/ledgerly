# Ledgerly backlog

Issues are drafted here first, then copied into GitHub Issues (one issue per story) and added to the
project board. Branch names reference the issue number, e.g. `feat/12-register`.

Story points use a simple 1 / 2 / 3 / 5 scale. "DoD" is the shared Definition of Done below.

## Definition of Done (every story)

- Code follows the package layout in SPEC §4 (thin controllers, logic in services, DTOs as records,
  entities never returned from the API).
- Every new endpoint has DTO validation (`@Valid`), a service unit test, a controller/integration
  test and an OpenAPI description.
- Errors use the RFC 7807 problem-details format; no stack traces in responses.
- Backend `./mvnw verify` and frontend `npm run lint && npm run format:check && npm test` pass
  locally and in CI.
- Merged through a pull request that references the issue.

---

## Sprint 1: Auth + Clients

**Sprint goal:** a user can register, log in, manage their own clients, and can never see another
user's data.

**Sprint exit criteria (SPEC §9):** Testcontainers integration tests for auth and data isolation;
Vitest tests for the forms; one Playwright test covering register → create client.

### S1-1 Database schema for users and clients (chore, 2 pts)

As a developer, I want versioned migrations for users and clients, so the schema is reproducible
in every environment.

Acceptance criteria:
- [ ] `V1__init.sql` creates `users(id, email UNIQUE, password_hash, business_name, created_at)` and
      `clients(id, user_id FK, name, email, address, created_at)` as in SPEC §5.
- [ ] Email uniqueness is case-insensitive (e.g. unique index on `lower(email)`).
- [ ] `clients.user_id` is indexed and `NOT NULL`.
- [ ] The app boots against a fresh Postgres with `ddl-auto: validate` and no Hibernate schema errors.
- [ ] A Testcontainers test confirms Flyway applies the migration cleanly.

### S1-2 Consistent API error format (chore, 2 pts)

As a frontend developer, I want every API error in the same shape, so the UI can show useful
messages.

Acceptance criteria:
- [ ] `common/GlobalExceptionHandler` returns RFC 7807 `application/problem+json` for validation
      errors (400 with a per-field `errors` map), not-found (404), conflict (409),
      unauthorized (401) and unexpected errors (500).
- [ ] 500 responses contain a generic message and never a stack trace or exception class name.
- [ ] WebMvc tests cover each mapping.

### S1-3 Register an account (feature, 3 pts)

As a freelancer, I want to sign up with my email, a password and my business name, so I can start
using Ledgerly.

Acceptance criteria:
- [ ] `POST /api/v1/auth/register` accepts `{email, password, businessName}`.
- [ ] Validation: well-formed email (max 254 chars); password 8–72 characters (the BCrypt input
      limit); business name 1–120 characters. Invalid input → 400 problem details listing fields.
- [ ] Email is normalized (trimmed, lower-cased); a duplicate email → 409.
- [ ] The password is stored only as a BCrypt hash; the response never includes the hash.
- [ ] Success → 201 with the user profile (id, email, businessName); the user is logged in
      (same token/cookie behaviour as S1-4).
- [ ] Frontend `/register` page uses React Hook Form + Zod with inline field errors, and shows the
      server's 409 message for a taken email.
- [ ] Tests: service unit tests (hashing, duplicate), integration test against Postgres, Vitest
      tests for the form's validation and error display.

### S1-4 Log in (feature, 3 pts)

As a registered user, I want to log in with my email and password, so I can reach my data.

Acceptance criteria:
- [ ] `POST /api/v1/auth/login` with valid credentials → 200 and a short-lived JWT access token
      (e.g. 15 minutes; expiry configurable).
- [ ] Wrong email or wrong password → the same 401 response (no hint about which was wrong).
- [ ] The JWT signing secret comes from an environment variable (`JWT_SECRET`), is listed in
      `.env.example` with a placeholder, and the app refuses to start if it is missing or too short.
- [ ] Token transport is decided and documented in `docs/adr/0001-auth-token-storage.md`:
      httpOnly `SameSite` cookie vs. in-memory bearer token, with the CSRF/XSS trade-off.
- [ ] Frontend `/login` page with form validation; on success it redirects to `/clients`.
- [ ] Tests: `JwtService` unit tests (issue, parse, expired, tampered), login integration tests
      (success, wrong password, unknown email), Vitest form tests.

### S1-5 Current user, protected routes and log out (feature, 3 pts)

As a logged-in user, I want the app to remember who I am and keep other people out, so my data
stays private.

Acceptance criteria:
- [ ] `GET /api/v1/auth/me` returns the current user's profile; without a valid token → 401.
- [ ] Spring Security config: `/api/v1/auth/register`, `/api/v1/auth/login`, `/api/v1/health`,
      `/swagger-ui/**` and `/v3/api-docs/**` are public; everything else requires authentication;
      sessions are stateless.
- [ ] CORS allows only the configured frontend origin (`FRONTEND_ORIGIN` env var).
- [ ] Frontend: an auth context plus a `ProtectedRoute` wrapper; unauthenticated visits to
      `/clients` redirect to `/login`, and a 401 from any API call sends the user to `/login`.
- [ ] Log out clears the token/cookie and returns to `/login`; the protected page is then
      unreachable.
- [ ] Tests: integration tests for 401 on a protected endpoint and expired token; Vitest test for
      the redirect.

### S1-6 Create a client (feature, 2 pts)

As a freelancer, I want to add a client with a name, email and address, so I can invoice them later.

Acceptance criteria:
- [ ] `POST /api/v1/clients` with `{name, email?, address?}` → 201 with the created client.
- [ ] Validation: name required (1–120 chars); email optional but well-formed; address ≤ 500 chars.
- [ ] The client is owned by the authenticated user (`user_id` from the token, never from the body).
- [ ] Frontend: "New client" form (React Hook Form + Zod) on the clients page.
- [ ] Tests: service unit test, controller/integration test, Vitest form test.

### S1-7 List and view clients (feature, 2 pts)

As a freelancer, I want to see all my clients, so I can find the one I need.

Acceptance criteria:
- [ ] `GET /api/v1/clients` returns only the current user's clients, sorted by name, paginated
      (`page`, `size` with a max size of 100).
- [ ] `GET /api/v1/clients/{id}` returns one client; a client that doesn't exist **or belongs to
      another user** → 404 (never 403, to avoid leaking existence).
- [ ] Frontend `/clients` page lists clients with loading, empty and error states (TanStack Query).

### S1-8 Edit and delete a client (feature, 3 pts)

As a freelancer, I want to fix a client's details or remove a client I no longer work with.

Acceptance criteria:
- [ ] `PUT /api/v1/clients/{id}` updates name/email/address with the same validation as create.
- [ ] `DELETE /api/v1/clients/{id}` → 204. (Once invoices exist in Sprint 2, deleting a client with
      invoices must be blocked with 409; leave a TODO linked to the Sprint 2 issue.)
- [ ] Both return 404 for another user's client.
- [ ] Frontend: edit form pre-filled with current values; delete asks for confirmation.
- [ ] Tests: service unit tests and integration tests for update, delete and not-found.

### S1-9 Data isolation test (test, 2 pts)

As the product owner, I want proof that one user can never read or change another user's clients.

Acceptance criteria:
- [ ] A Testcontainers integration test registers users A and B; A creates a client; B's
      `GET`, `PUT` and `DELETE` on that client all return 404, and B's list is empty.
- [ ] The test runs in CI.

### S1-10 End-to-end test: register → create client (test, 3 pts)

As a developer, I want one browser test of the main happy path, so regressions in the wiring
between frontend and backend are caught.

Acceptance criteria:
- [ ] Playwright is added to `frontend/` (pinned version) with one test: register a new user, land
      on `/clients`, create a client, see it in the list.
- [ ] CI runs it against the backend + Postgres (service container or docker compose) and uploads
      the Playwright report on failure.
- [ ] No real external services are called.

### S1-11 Project process setup (chore, 1 pt)

As the team, we want the GitHub workflow from SPEC §8 in place before feature work starts.

Acceptance criteria:
- [ ] GitHub Projects board with columns Backlog / Sprint / In Progress / In Review / Done.
- [ ] Sprint 1 milestone; issues S1-1 … S1-10 created from this file and added to it.
- [ ] Branch protection on `main`: PRs required, CI must pass, 1 review (self-review checklist if solo).
- [ ] `.github/pull_request_template.md` with what/why, screenshots, test evidence and checklist.
- [ ] Dependabot enabled for Maven, npm and GitHub Actions.

**Sprint 1 total:** 26 points.
