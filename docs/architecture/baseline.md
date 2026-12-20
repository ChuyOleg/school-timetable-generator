# School Scheduler Initial Setup baseline

Verified on December 20, 2026, on `chore/ai-lab-initial-setup`.

## Git baseline

| Commit | Role in the baseline |
| --- | --- |
| `c797798b6ea02940a2744815745d7bae30c0cfe1` | Starting point from `develop`. |
| `d994d9f80f2a9324509267b7d7d054b6a8849b8a` | Aligned PostgreSQL credentials and Flyway configuration, pinned Compose to PostgreSQL major 15, and isolated its data in a new named volume. |
| `4d901412e099ad96625c70509ae49205a91c2d14` | Updated the AppComponent route-rendering tests. This is the verified baseline HEAD. |

## Verification results

| Check | Result |
| --- | --- |
| Backend build and unit tests | An offline Maven `clean verify` in a temporary copy built the executable JAR. Surefire reported 90 tests, with **88 passed**, 2 skipped, and no failures or errors. |
| Frontend unit tests | **9 passed** with `npm test -- --watch=false --browsers=ChromeHeadless --progress=false` after the AppComponent test update. |
| Frontend production build | `npm run build` passed. The initial bundle was **879.49 kB** and exceeded the **500 kB** warning budget by **379.49 kB**. |
| Isolated runtime smoke test | The JAR built from baseline HEAD started against **PostgreSQL 15.20**. The Flyway history recorded versions **1–3** as successful. Hibernate completed schema validation, and `GET /school-timetable-generator-api/v3/api-docs` returned **HTTP 200**. |

The runtime test used a standalone PostgreSQL container with a new named volume and the Spring Boot JAR running on the host. PostgreSQL and Spring Boot used loopback ports `15432` and `18080`. The test JVM and container were stopped after verification, and the test volume was retained.

## Known limitations

- Full Docker Compose startup remains unverified. The smoke test covered PostgreSQL and Spring Boot through the OpenAPI request.
- PostgreSQL role separation remains open. On a fresh Compose volume, the backend uses the same login as `POSTGRES_USER`, which the image creates as a PostgreSQL superuser.
- Two backend tests remain disabled, one in `EvolutionaryAlgorithmTest` and one in `TimetablePopulationGeneratorTest`.
- Existing work in `backend/docs/` and `backend/postgres-mcp/` remains untracked and uncommitted.
