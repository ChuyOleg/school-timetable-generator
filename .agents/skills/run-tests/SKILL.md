---
name: run-tests
description: Run and report School Scheduler backend and frontend tests. Use for targeted, quick, or full test verification and when preparing changes for review.
---

# Run tests

Select the smallest useful test scope for the request and changed modules. Check `git status --short` first and preserve existing changes and local artifacts.

## Modes

- **Targeted** — run the relevant tests first. From `backend/`, use `mvn "-Dtest=ClassName" test` for a unit test. For an integration test use `mvn -Pintegration "-Dit.test=ClassNameIT" verify`; this also runs the unit suite. For Angular, use `npm test -- --watch=false --browsers=ChromeHeadless --include=path/to/file.spec.ts` from `frontend/` with a path relative to `src/`.
- **Quick** — run `powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\run-tests.ps1` from the repository root. It runs backend unit and frontend unit tests and reports both exit codes.
- **Full** — run `mvn verify -Pintegration` from `backend/` and `npm test -- --watch=false --browsers=ChromeHeadless` from `frontend/`. The Maven profile includes PostgreSQL integration tests through Testcontainers. Run both suites and report each outcome.
- **Clean** — when a clean build is requested or stale outputs are suspected, use `mvn clean verify -Pintegration` for the backend and run frontend tests as in Full. Check whether `target/` contains local artifacts worth preserving before cleaning. Use a temporary copy if needed.

## Environment and results

Use the installed Java 17, Maven, Node and project dependencies. Set `CHROME_BIN` if Chrome cannot be found. Integration tests need Docker; check the Docker context and existing resources before running them. Let Testcontainers manage its own isolated database. Do not connect tests to a shared database or stop unrelated containers or remove existing volumes.

Report commands, exit codes, test counts, failures and skips. Distinguish environment failures from test failures and state which suites were not run. If a test fails, inspect its report under `backend/target/` or the frontend output before deciding whether a focused rerun is useful. Keep credentials and tokens out of reports.
