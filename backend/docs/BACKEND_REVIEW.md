# Backend review

## Overview

Spring Boot 3 / Java 17 REST API for a school timetable generator. It uses JWT authentication, PostgreSQL + Flyway, JPA/MapStruct, and a synchronous genetic algorithm.

## Priorities

| Priority | Finding | Improvement |
|---|---|---|
| Critical | **Broken object-level authorization (IDOR).** `Subject`, `Teacher`, `Room`, `Group`, `ShiftsIntersection`, and `TimeTable` read/update/delete by global ID. `LessonService` exposes all lessons (`findAll`) and never checks ownership. A user can access another user's data by guessing an ID. | Use repository methods scoped by `id` **and** `userId`; derive ownership through joins for lessons. Load the owned entity once before mutation/deletion. Add integration tests for cross-user access. |
| Critical | Request references are not ownership-validated. A user can attach another user's subject, teacher, room, or group to a new/update DTO. | Resolve every referenced ID within the current user's scope; reject missing/foreign references. Prefer command DTOs containing IDs rather than nested mutable DTO graphs. |
| High | The JWT signing key has a committed default value in `application.yml`. Deploying without an environment variable makes token forgery possible for anyone with the source. | Remove the default; fail startup when the secret is absent. Store a sufficiently strong Base64 secret in a secret manager/environment. |
| High | `GET /timetables/generate` runs up to 5,000 generations synchronously on a servlet thread. A few requests can exhaust the 20 Tomcat threads. | Make generation a bounded background job (POST + job ID/status), limit concurrent jobs per user, and apply time/cancellation limits. |
| High | Fitness evaluation fetches the current user and shift intersections for every individual. At defaults this can reach about 200,000 database queries per generation request. | Fetch immutable user inputs once before the loop and pass them in a generation context; do not access the database from per-individual scoring. |
| High | Update methods map DTOs into detached entities, dropping fields absent from DTOs (owner, audit data and future fields). They also use `existsById` then `save/delete`, causing extra queries and race windows. | In one `@Transactional` method, load the owned entity, mutate only allowed fields, then rely on dirty checking. |
| Medium | Scheduled native `@Modifying` deletes are invoked outside an explicit transaction; they can fail with `TransactionRequiredException`. Empty `IN (:userIdSet)` is also database-dependent. | Put the cleanup workflow in a transactional service method; skip entity-delete queries when the set is empty. |
| Medium | `TimeTable` maps lessons with no `orphanRemoval`; update does not resolve time slots. Removed lessons can remain in the database and supplied lesson references are not normalized. | Model the aggregate explicitly: set both sides of `Lesson`/`TimeTable`, use `orphanRemoval = true` if appropriate, and validate/load references before persistence. |
| Medium | Domain “not found” exceptions return **400**, and `ShiftsIntersectionProcessingException` is not handled (thus 500). Malformed/expired JWTs can also become generic 500 responses. | Use `ProblemDetail`/`@RestControllerAdvice`: 400 validation, 401 authentication, 403 authorization, 404 missing resource, 409 unique-conflict. Handle JWT parse failures in the filter. |
| Medium | Auth request DTOs have no bean-validation constraints; duplicate registration ends as a database error. Public `existsByEmail` enables email enumeration. | Add `@Email`, `@NotBlank`, password policy and `@Valid`; translate unique violations to 409. Consider removing/rate-limiting the existence endpoint. |
| Medium | Common queries filter by `user_id` and cleanup filters by dates, but the migration has no dedicated indexes for these columns. PostgreSQL does not create FK indexes automatically. | Add Flyway indexes for `user_id`, `modified_date`, and frequently joined FK columns; confirm with `EXPLAIN ANALYZE`. |
| Low | `DtoValidator` manually creates a validation factory, controllers omit `@Valid`, and error formatting is duplicated. | Inject Spring's `Validator`, use `@Valid` at the boundary, and centralize validation errors. |
| Low | `@EnableWebMvc` disables several Spring Boot MVC auto-configurations and is unnecessary for CORS customization. | Remove it unless full MVC takeover is intentional. |
| Low | Spring Boot 3.0.2 and pinned library versions are old. | Upgrade Spring Boot and dependencies; run dependency/security scanning in CI. |

## Verified test status

`mvn test` failed: **116 tests executed, 22 errors, 2 skipped**. Errors include obsolete references to `StepsRunner`, removed holder methods, old `FitnessFunctionContext` constructor, and removed `TimeSlotDto` methods. The suite is not a reliable release gate until stale tests/classes are reconciled; run a clean build in CI.

## Positive points

- Flyway migrations, JWT-based stateless sessions, auditing, DTO mapping, and algorithm unit tests are present.
- Creation of several root entities correctly assigns the authenticated user server-side.
- Configuration already caps DB connections and algorithm population size.

## Suggested order

1. Fix ownership/reference validation and security-secret handling.
2. Make timetable generation bounded and remove per-individual database calls.
3. Repair tests; add controller/service integration tests for authorization, validation, and persistence.
4. Refactor updates/transactions and add database indexes.
