# Sprint 3 review: Expenses + Receipts AI (2026-11-29)

- **Shipped:** expenses CRUD with category/date filters; receipt upload (magic-byte type check, 10 MB limit, daily cap) with async extraction behind `ReceiptExtractor`; `FakeReceiptExtractor` for tests/CI and `OllamaReceiptExtractor` (free local vision model, JSON schema, retries); strict `ReceiptJsonParser`; scan → review pre-filled form → save flow in the UI.
- **Tests:** parser edge cases, Ollama adapter against a mocked HTTP server (retries, no retry on 4xx, PDF→PNG), worker failure paths, Testcontainers tests for upload/poll/isolation and expenses; Vitest tests for the three new pages; Playwright scan-receipt-to-expense. No real model calls in tests or CI.
- **Evaluation:** on 100 SROIE receipts with `qwen3-vl:4b` on a local GPU: vendor 88%, date 95%, total 97%, all three 84%; p50 12 s per receipt (see RESULTS.md). Running the real model surfaced three bugs (Boot 4 wiring, slow thinking mode, oversized images), all fixed with tests.
- **Decisions:** typed receipt columns instead of JSONB; free local model instead of a paid API.
- **Process:** solo sprint; delivered on `feat/sprint-3-expenses-receipts`, to be merged into `main` by pull request.
