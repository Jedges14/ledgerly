# Working rules
- Read SPEC.md first. Implement only the milestone I ask for; stop and summarize when it's done.
- Never invent results. Every metric in README.md or RESULTS.md must come from a command you actually ran in this repo, and RESULTS.md records that command, the date and the git commit.
- If a number looks too good (e.g. >99% accuracy), assume a bug or data leak and investigate before reporting it.
- Never commit secrets, API keys, .env files, personal financial data or data that the license forbids redistributing. Use .env.example with placeholder values.
- Write tests alongside code, not at the end. A milestone is not done until its tests pass locally and in CI.
- Use small, focused commits with clear messages (Conventional Commits style: feat:, fix:, test:, docs:, chore:).
- Prefer simple, well-known libraries over clever ones. Pin dependency versions.
- Check current docs for library/model/API names and versions rather than relying on memory; model names and free-tier hosting terms change.
- Ask me before: adding a paid service, changing the stack in SPEC.md, deleting data, or force-pushing.

# Project rules
- Follow the package layout and layering in §4. Ask before adding a new framework.
- Money is always `BigDecimal`. Flag any `double` used for money as a bug.
- Every new endpoint ships with: DTO validation, a service unit test, a controller/integration test, and an OpenAPI description.
- No real LLM calls in tests or CI; use `FakeReceiptExtractor`.
- Work through GitHub issues: reference the issue number in branch names (`feat/12-invoice-status`) and PR titles.
- Don't claim coverage or test counts anywhere until JaCoCo/Vitest reports produce them; copy the numbers into RESULTS.md with the commit hash.
