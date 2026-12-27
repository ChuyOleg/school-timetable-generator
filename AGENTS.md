# School Scheduler

## Project structure

- `backend/` is a Java 17 Spring Boot REST API. Controllers call services backed by Spring Data JPA. The evolutionary timetable generator lives under `backend/src/main/java/ip91/chui/oleh/algorithm/`.
- `frontend/` is an Angular 15 SPA built with Node.js 18. Routes, components, and API services live under `frontend/src/app/`.
- `backend/src/main/resources/db/migration/` contains the Flyway migrations. Root `docker-compose.yml` defines the frontend, backend, and PostgreSQL services. See [the verified baseline](docs/architecture/baseline.md) for test results and runtime coverage.

## Build and test

| Directory | Build | Test |
| --- | --- | --- |
| `backend/` | `mvn clean verify` compiles, runs the unit suite, and packages `target/school-generator-api.jar`. | `mvn test` runs unit tests without PostgreSQL. `mvn verify -Pintegration` runs unit and PostgreSQL Testcontainers integration tests and requires Docker. |
| `frontend/` | Run `npm ci` when installing dependencies, then `npm run build`. | `npm test -- --watch=false --browsers=ChromeHeadless` runs Jasmine and Karma once. Set `CHROME_BIN` if Chrome is not discovered. |

GitHub Actions builds both modules and runs the backend tests. Run the relevant frontend tests locally for frontend changes.

## PostgreSQL and Docker

- For Docker Compose, use the root `.env.example` as the template for root `.env`; Compose loads it automatically for interpolation. Root `.env.*` files are ignored except `.env.example`. Use `backend/.env.example` for host-side Maven Flyway settings. Keep real credentials and JWT signing keys out of source, commits, logs, and reports.
- Compose pins `postgres:15-alpine` and mounts `postgres15_data` at `/var/lib/postgresql/data`. Keep the legacy `postgre_spring_volume` intact. Confirm the Docker context, target database, ports, and volume identity before starting a runtime check.
- Use a uniquely named container and a fresh volume for isolated runtime tests, and bind test ports to loopback. Spring Boot runs Flyway at startup. Leave Flyway clean disabled, preserve applied migration files, and avoid shared databases for tests. Stop only the resources started for the test and retain existing volumes.

## Changes and validation

- Check `git status` before editing. Keep work within the requested scope and preserve existing tracked changes, untracked files, and local artifacts. Use a temporary build directory when a clean build would remove outputs that need to be kept.
- Review the diff and run checks relevant to the change. Report what changed, commands and outcomes, failures or skips, and what remains unverified.
- Commit or push only with explicit user authorization. Review the staged diff before an authorized commit.
