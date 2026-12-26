---
name: run-tests
description: Run and report School Scheduler backend and frontend tests. Use for targeted, quick, or full test verification and when preparing changes for review.
---

# Run tests

Select the smallest useful test scope for the request and changed modules. Check `git status --short` first and preserve existing changes and local artifacts.

## Modes

- **Targeted** — run the relevant tests first. From `backend/`, use `mvn "-Dtest=ClassName" test` for a unit test. For a PostgreSQL integration test, use `mvn -Pintegration "-Dit.test=ClassNameIT" verify`; this also runs the unit suite. For Angular, use `npm test -- --watch=false --browsers=ChromeHeadless --include=path/to/file.spec.ts` from `frontend/` with a path relative to `src/`.
- **Quick** — run `powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\run-unit-tests.ps1` from the repository root. It runs backend unit and frontend unit tests and reports both exit codes.
- **Full** — run `mvn verify -Pintegration` from `backend/` and `npm test -- --watch=false --browsers=ChromeHeadless` from `frontend/`. Run both suites and report each outcome.
- **Clean** — when a clean build is needed, use `mvn clean verify -Pintegration` for the backend and run frontend tests as in Full. Check whether `target/` contains local artifacts worth preserving before cleaning. Use a temporary copy if needed.

## Environment and results

Use the installed Java 17, Maven, Node and project dependencies. Set `CHROME_BIN` if Chrome cannot be found. PostgreSQL integration tests require Docker. Check the Docker context before running them. Testcontainers creates an isolated database and binds its test port to loopback. Do not connect tests to a shared database or stop unrelated containers or remove existing volumes.

On Windows, Mockito/Byte Buddy may need the JVM Attach API through a named pipe. If a Maven run inside a restricted Codex sandbox reports Surefire `Corrupted STDOUT` together with an `[attach] could not open ... pipe` error, retry the same Maven command with the required sandbox escalation. This is an execution permission issue; do not change the test or Maven configuration based only on that symptom. A normal local PowerShell run outside the sandbox does not need this escalation.

Report commands, exit codes, test counts, failures and skips. Distinguish environment failures from test failures and state which suites were not run. If a test fails, inspect its report under `backend/target/` or the frontend output before deciding whether a focused rerun is useful. Keep credentials and tokens out of reports.
