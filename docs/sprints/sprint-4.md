# Sprint 4 review: Dashboard + Deploy (2026-11-30)

- **Shipped:** `GET /dashboard/summary` (revenue from invoices paid in the month via a new `paid_at`, outstanding/overdue, expenses by category, net) and a dashboard page with stat tiles and a Recharts bar chart with a table view; optional demo-account seeder; multi-stage Dockerfiles (non-root JRE backend, nginx SPA) and a full-stack compose profile; Render Blueprint + Neon setup; CI builds both images; post-deploy Playwright smoke workflow.
- **Tests:** dashboard service unit tests and Testcontainers tests (incl. isolation and an empty month), demo-seeder tests, dashboard page tests; containerized stack smoke-tested locally (health, SPA deep links, CORS, demo login); the deployed smoke spec passes against the local stack.
- **Bugs caught:** the demo dashboard was empty on the 1st of a month (seeded expenses fell in the previous month); fixed by clamping and tested. Login still redirected to Clients after the dashboard became home; fixed.
- **Not done:** the live deploy needs Neon and Render accounts created by the owner; no public URL yet.
- **Process:** solo sprint; delivered on `feat/sprint-4-dashboard-deploy` (stacked on Sprint 3).
