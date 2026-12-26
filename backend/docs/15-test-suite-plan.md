# Restore a reliable test baseline

Source: [Backend review, verified test status](BACKEND_REVIEW.md#verified-test-status).

- Run `mvn clean test` to distinguish stale compiled artifacts from current source failures; use the review's reported failures as a starting point.
- Reconcile obsolete `StepsRunner`, holder methods, `FitnessFunctionContext` construction, and `TimeSlotDto` usage with current behavior. Remove tests only for intentionally removed functionality.
- Preserve meaningful algorithm assertions; use deterministic fixtures where randomness affects results.
- Add focused authorization, validation, persistence, and job tests alongside their respective fixes.
- Make `mvn clean verify` a CI gate; investigate skipped tests and require explicit reasons for remaining skips.

## Implementation steps

1. Reproduce failures from a clean checkout/build and group them into test-compilation errors, runtime failures, outdated assertions, and environment problems. The review's counts are historical evidence, not a guaranteed current result.
2. Check whether references to removed classes exist in source or only under `target`. If cleaning removes the failures, fix CI/build hygiene rather than restoring obsolete production APIs.
3. Update affected fixtures and mocks to current constructor signatures and data models. For removed algorithm abstractions, test the replacement's externally meaningful behavior instead of copying old implementation details.
4. Make algorithm tests reproducible through controlled random seeds or deterministic collaborators. Keep assertions around fitness, collisions, and constraints meaningful after refactoring.
5. Add database-backed tests for transaction rollback, orphan removal, and scoped queries using PostgreSQL, since native cleanup SQL and constraints may behave differently in an in-memory database.
6. Configure CI to run unit tests and any integration-test phase on every proposed change. Supply explicit test secrets and database configuration; ensure integration tests are discovered rather than silently excluded.

## Acceptance criteria

- Both `mvn clean test` and `mvn clean verify` pass without depending on previous build output or a developer's local database.
- Every skipped test has a documented reason, and authorization/persistence regression cases actually execute in CI.
- Repair the baseline early, then add targeted cases as each fix lands; reserve broad dependency upgrades until the baseline is reliable.
