# Sprint 3 review: Expenses + Receipts AI (2026-11-29)

- **Shipped:** expenses CRUD with category/date filters; receipt upload (magic-byte type check, 10 MB limit, daily cap) with async extraction behind `ReceiptExtractor`; `FakeReceiptExtractor` for tests/CI and `OllamaReceiptExtractor` (free local vision model, JSON schema, retries); strict `ReceiptJsonParser`; scan → review pre-filled form → save flow in the UI.
- **Tests:** parser edge cases, Ollama adapter against a mocked HTTP server (retries, no retry on 4xx, PDF→PNG), worker failure paths, Testcontainers tests for upload/poll/isolation and expenses; Vitest tests for the three new pages; Playwright scan-receipt-to-expense. No real model calls in tests or CI.
- **Evaluation:** SROIE harness built and smoke-tested; the accuracy run needs the model downloaded (~3.3 GB) and CPU time, so it is pending. No accuracy number is claimed until RESULTS.md has one.
- **Decisions:** typed receipt columns instead of JSONB; free local model instead of a paid API.
- **Process:** solo sprint; delivered on `feat/sprint-3-expenses-receipts`, to be merged into `main` by pull request.
