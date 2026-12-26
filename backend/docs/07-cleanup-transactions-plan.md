# Make scheduled cleanup transactional

Priority: Medium. Source: [Backend review](BACKEND_REVIEW.md).

- Keep `SchedulingService` as a trigger and delegate cleanup to public transactional methods on a separate service so Spring transaction interception applies.
- Run stale-timetable cleanup and stale-base-entity cleanup within their respective transaction boundaries.
- Skip base-entity deletion queries when the eligible user-ID set is empty; preserve foreign-key-safe deletion order.
- Verify against PostgreSQL: successful deletion, empty input, and rollback when a dependent deletion fails.

## Implementation steps

1. Extract public `deleteStaleTimetables` and `deleteStaleBaseEntities` operations into a cleanup service with `@Transactional`; scheduled methods delegate across the bean boundary.
2. Select eligible users and execute the related native deletes in the same base-entity cleanup transaction. Return immediately when no eligible user IDs exist.
3. Review dependencies before deletion: groups reference teachers, teachers link subjects, and standalone lessons can reference all base entities. Exclude still-referenced records or remove dependents only under an explicit lifecycle rule.
4. Keep native-query behavior separate from JPA cascades: the schema's `ON DELETE CASCADE` governs native deletes. Avoid retaining stale managed entities after bulk operations.
5. Log deletion counts and failures so failed scheduled runs are visible. Preserve the existing retention periods unless requirements change.

## Acceptance criteria

- Both scheduled workflows complete without transaction-required errors.
- A forced middle-step failure leaves no partial cleanup, and an empty candidate set executes no `IN` deletion.
- Recent data and still-referenced records survive; database foreign keys remain valid.
