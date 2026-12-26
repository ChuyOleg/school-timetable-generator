# Update managed entities transactionally

Priority: High. Source: [Backend review](BACKEND_REVIEW.md).

- Make mutation service methods transactional and load each entity through an ownership-scoped query.
- Apply allowed DTO fields to the managed entity, manually or with MapStruct `@MappingTarget`; exclude ID, owner, and audit fields.
- Resolve associations through the shared reference-validation approach and define null handling for updates.
- Remove `existsById` checks and detached replacement entities; use dirty checking for updates and delete the loaded entity.
- Verify ownership and creation timestamps survive updates and failed mutations roll back completely.

## Implementation steps

1. Refactor one simple entity first, then apply the pattern to all update/delete services: resolve current user, load the owned entity, validate input, mutate, and map the response within one transaction.
2. Add MapStruct update methods with `@MappingTarget` where useful. Explicitly ignore generated IDs, ownership, creation timestamps, and associations handled by reference resolvers.
3. Document whether existing update endpoints replace all editable values or support partial changes. Match null handling to that contract instead of globally ignoring every null.
4. Reconcile child collections separately; replacing a managed collection can lose children or interfere with orphan removal.
5. Remove redundant `save` calls for managed updates. If simultaneous edits need conflict detection, introduce `@Version` with a migration and return 409 for stale versions.

## Acceptance criteria

- Updating one editable field preserves unrelated fields and creation metadata; modification metadata advances normally.
- Reference-validation failure rolls back all changes, and deletion performs no global-ID existence probe.
- Use the [aggregate plan](08-timetable-aggregate-plan.md) for timetable child reconciliation.
