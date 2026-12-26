# Backend roadmap

This is the current, concise backend backlog. The numbered plan files and `BACKEND_REVIEW.md` are source notes; their old status and estimates are not current unless repeated here.

## Current state

- PR #59 added PostgreSQL-backed authentication/security regression tests and Testcontainers support. It was merged into `develop` on 2026-12-25.
- The PR adds coverage for authentication behavior. It does not close cross-user object access or remove the JWT secret fallback.
- Existing integration tests have passed locally in the recent validation run. The historical failure count in `BACKEND_REVIEW.md` is not a current test result.

## Prioritized work

### 1. Remove the committed JWT signing-key fallback

**Priority: urgent security configuration.** `backend/src/main/resources/application.yml` still supplies a hard-coded fallback for `SCHOOL_TIMETABLE_GENERATOR_SIGNING_KEY`. `JwtService` decodes it only when signing or parsing a token and does not validate configuration at startup.

- Require an externally supplied Base64 key and validate its decoded length at startup.
- Give local and test environments explicit non-production configuration without committing a reusable signing key.
- Add tests for missing, malformed, undersized, and valid keys, plus rejection of tokens signed by a different key.
- If the fallback has ever been used by a deployed instance, rotate that key as a deployment step.

Source notes: `03-jwt-secret-plan.md`.

### 2. Close cross-user object access and reference injection

**Priority: critical before exposing the application to users.** Current code still has global ID reads and writes. For example, `LessonService.getAll()` calls `findAll()`, and its get/update/delete paths use unscoped IDs. Similar `existsById` and `findById` patterns remain in resource services.

- Scope every request-facing read, update, and delete to the authenticated user.
- Validate ownership of every supplied relationship ID before create/update, including nested lesson and timetable relationships.
- Use the same not-found behavior for foreign and nonexistent IDs, and ensure rejected writes leave the database unchanged.
- Add two-user PostgreSQL HTTP integration tests covering list, read, update, delete, nested references, and transaction rollback.
- Audit inconsistent legacy relationships before deciding how to repair or quarantine them.

Source notes: `01-object-authorization-plan.md` and `02-reference-ownership-plan.md`.

### 3. Make the backend test suite a reliable gate

- Reconcile `BACKEND_REVIEW.md`'s historical test failures with current test execution; do not delete tests solely to make the count pass.
- Keep unit tests and PostgreSQL integration tests clearly separated and make CI execute the intended suites.
- Record any remaining skips and confirm security regression tests run in CI.

Source notes: `15-test-suite-plan.md`. PR #59 established the integration-test foundation; this item is about the whole suite and CI behavior.

### 4. Fix persistence and transaction correctness

- Update managed entities instead of replacing them from partial DTOs.
- Make cleanup operations transactional and handle empty user sets safely.
- Define timetable/lesson aggregate ownership and deletion behavior, then test rollback and orphan handling with PostgreSQL.

Source notes: plans `06-managed-entity-updates-plan.md`, `07-cleanup-transactions-plan.md`, and `08-timetable-aggregate-plan.md`.

### 5. Validate API inputs and standardize errors

- Add request-boundary bean validation and consistent 400/401/403/404/409 responses.
- Ensure malformed and expired JWTs become authentication failures rather than generic server errors.
- Update API documentation and frontend callers if write DTOs change.

Source notes: plans `09-api-errors-plan.md`, `10-auth-validation-plan.md`, and `12-bean-validation-plan.md`.

### 6. Reduce generation cost before changing its execution model

- Load user-specific fitness inputs once per generation instead of querying inside individual scoring.
- Measure representative workloads and query counts after the data-loading change.
- Only then decide whether generation needs bounded asynchronous jobs; the current endpoint is synchronous and that change affects the API and frontend.

Source notes: plans `05-fitness-database-access-plan.md`, `04-generation-jobs-plan.md`, and `ALGORITHM_PERFORMANCE_TESTING.md`.

### 7. Defer maintenance work until the security and correctness baseline is stable

Add indexes based on query patterns and measurements. Review MVC configuration and dependency upgrades separately, with a passing test baseline.

Source notes: plans `11-database-indexes-plan.md`, `13-mvc-configuration-plan.md`, and `14-dependency-upgrade-plan.md`.

## Out of scope for this roadmap

`backend/postgres-mcp/` is a local database-inspection utility and is not required for the backend backlog. Decide separately whether to maintain and document it as a supported developer tool.
