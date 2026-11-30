# Sprint 1 review: Auth + Clients (2026-11-29)

- **Shipped:** register/login/me with BCrypt + HS256 JWT, protected routes, CORS limited to the frontend origin, RFC 7807 errors, clients CRUD scoped per user.
- **Tests:** unit tests for `AuthService`, `JwtService` and `ClientService`; Testcontainers integration tests for auth, clients and cross-user data isolation; Vitest + MSW tests for the login, register and clients forms; Playwright register → create client.
- **Decisions:** bearer token in `sessionStorage` instead of an httpOnly cookie ([ADR 0001](../adr/0001-auth-token-storage.md)).
- **Process:** solo sprint (no reviewer); delivered on branch `feat/sprint-1-auth-clients` with green CI, to be merged into `main` by pull request.
- **Carry-over:** GitHub Projects board, branch protection, PR template and Dependabot (S1-11) are still to do on github.com.
