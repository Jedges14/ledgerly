# Sprint 2 review: Invoices (2026-11-29)

- **Shipped:** invoices with line items; `InvoiceCalculator` (BigDecimal, scale 2, HALF_UP; totals computed, not stored); status state machine (DRAFT→SENT→PAID/OVERDUE→PAID); edit/delete only while DRAFT; list filters by status and client with pagination; invoice list, form (live totals preview) and detail pages.
- **Tests:** calculator rounding cases, every one of the 12 illegal status transitions, service unit tests, Testcontainers integration tests (totals, lifecycle, filters, validation, isolation); Vitest tests for the three invoice pages; Playwright create → Sent → Paid.
- **Coverage target:** SPEC asks for ≥ 90% line coverage on `invoice/`; the measured value is in [RESULTS.md](../../RESULTS.md).
- **Process:** solo sprint (no reviewer); delivered on branch `feat/sprint-2-invoices` (stacked on Sprint 1), to be merged into `main` by pull request.
- **Next:** Sprint 3 (expenses + receipt extraction with a free local model behind `ReceiptExtractor`) and Sprint 4 (dashboard + deploy).
