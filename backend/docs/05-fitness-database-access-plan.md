# Remove database access from fitness evaluation

Priority: High. Source: [Backend review](BACKEND_REVIEW.md).

- Load the current user's shift intersections and other generation inputs once before the algorithm starts.
- Pass an immutable, job-scoped generation context into fitness evaluation; remove authentication and repository calls from `TimetableFitnessFunction`.
- Keep mutable scoring data local to each evaluation and avoid sharing managed JPA entities across worker threads.
- Reuse the approach for standalone fitness checks.
- Verify scores remain equivalent and database query counts do not grow with population size or generation count.

## Implementation steps

1. Introduce a generation-input loader that resolves user ID, shift intersections, groups, limits, teachers, rooms, and subjects before creating the initial population.
2. Materialize everything needed by scoring while the loading transaction is open. Convert inputs into detached value objects or immutable DTOs to prevent later lazy-loading queries.
3. Pass this context explicitly through algorithm/scoring entry points. Keep `FitnessFunctionContext` for mutable per-individual calculations and keep shared inputs read-only.
4. Remove `AuthenticationService` and `ShiftsIntersectionRepository` dependencies from `TimetableFitnessFunction`. Update configuration wiring, fines checking, and affected test constructors.
5. Review shift transformation/rollback: scoring must not mutate shared input snapshots or leave lesson values transformed when an exception occurs.

## Acceptance criteria

- Query instrumentation shows no database calls during population iteration or scoring.
- With identical fixtures and random seeds, fitness results are unchanged.
- Two users can generate concurrently without mixing shift mappings or other inputs; source changes affect subsequent jobs rather than changing a running snapshot.
