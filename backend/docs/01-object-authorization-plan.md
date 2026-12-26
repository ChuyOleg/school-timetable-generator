# Fix object-level authorization

Priority: Critical. Source: [Backend review](BACKEND_REVIEW.md).

This plan closes access to another user's persisted objects through guessed IDs. Authentication alone does not authorize an object: every request must resolve its target within the authenticated user's scope before returning data or changing persistent state.

Implement together with [reference validation](02-reference-ownership-plan.md). This plan authorizes existing targets and nested records; plan 02 resolves relationships supplied in requests. Both are necessary to prevent cross-user reads and writes.

## Current behavior and affected code

Paths below are relative to `src/main/java/ip91/chui/oleh/`.

| Area | Current behavior | Required change |
|---|---|---|
| `service/SubjectService`, `TeacherService`, `RoomService`, `GroupService` | Lists use `findAllByUserId`, but single reads use `findById`; updates/deletes use global `existsById`. Updates map DTOs to replacement entities. | Keep scoped lists; scope every target lookup and mutate the loaded entity. |
| `service/ShiftsIntersectionService` | List is scoped; update/delete use global IDs. There is no single-read endpoint. | Add owned lookup for update/delete without adding a new endpoint. |
| `service/LessonService` | List uses `findAll`; reads, updates, and deletes are global. `Lesson` has no `user` field. | Introduce explicit ownership queries through relationships for both lists and individual targets. |
| `service/TimeTableService` | `getForUser` is scoped, but update/delete use global IDs. Delete calls `deleteAllByTimeTableId` before deleting the parent. | Authorize the persisted timetable first, then handle its lessons within the same transaction. |
| `service/TeacherService.update` | Deletes max-lesson limits using a DTO-mapped limits entity. | Authorize the teacher first and derive dependent IDs from its persisted limits. |
| `exception/GlobalExceptionHandler` | Processing exceptions generally return 400; `ShiftsIntersectionProcessingException` has no dedicated handler. | Give missing/foreign targets a shared 404 path. Preserve validation errors as 400. |

Existing routes remain unchanged. Most updates use `PUT /<resource>` with the target ID in the body; the body ID therefore requires the same ownership check as an ID in a URL. Timetables have `GET /timetables` for the current user's timetable, rather than `GET /timetables/{id}`.

## Ownership and API contract

| Resource | Ownership rule |
|---|---|
| Subject, teacher, room, group, shift intersection, timetable | Persisted `user.id` equals the authenticated user's ID. |
| Lesson attached to a timetable | Timetable owner is the current user; group, teacher, subject, and optional room must also have that owner. |
| Standalone lesson (`timeTable == null`) | Group defines the owner; teacher, subject, and optional room must have the same owner. |
| Limits and other nested records | Access follows the authorized parent. A nested ID alone never grants permission to update or delete it. |
| Time slot | Shared catalog entry; validate against the catalog rather than adding a user-ownership rule. |

- Obtain the user ID from the authenticated principal. Never accept an owner ID from a DTO, query parameter, or header as authorization evidence.
- A foreign target and an unknown target return the same 404 status and response shape, with a neutral message such as `Resource not found`. Do not disclose the actual owner or perform a second global lookup to distinguish the cases.
- Lists return only accessible records; an empty list is a successful result. Keep the existing no-timetable behavior of `getForUser` unless changing that API contract separately.
- An update with a missing required target ID remains a 400 validation error. For a structurally valid update, authorize the target before resolving references or performing dependent writes.
- Preserve authentication enforcement in the security filter chain. The current-user accessor must fail if a valid authenticated `User` is unavailable; it must never fall back to an unscoped query.
- Ownership is immutable through these endpoints. An update cannot transfer a root object, move a lesson into another user's group, or adopt another user's nested record.

## Implementation steps

### 1. Centralize access to the current user

Introduce a small `CurrentUser` component with `requireUserId()` and, where creation needs it, `requireUser()`. Extract the existing behavior from `AuthenticationService.extractPrincipalFromSecurityContextHolder()` so CRUD services do not need the login/registration service just to obtain the principal.

Check that authentication exists, is authenticated, and contains the expected `User` principal with an ID. Use an authentication exception handled consistently by the security layer. Resolve the user once per service operation and pass that ID explicitly to repository methods. Scheduled cleanup remains a separate system workflow and must not depend on an HTTP principal.

### 2. Add owned repository lookups

Add the following shape to `SubjectRepository`, `repository/teacher/TeacherRepository`, `RoomRepository`, `GroupRepository`, `ShiftsIntersectionRepository`, and `TimeTableRepository`, using the corresponding entity type:

```java
Optional<Subject> findByIdAndUserId(Long id, Long userId);
```

The predicate must include both the primary key and `user.id`. Keep existing `findAllByUserId` and `TimeTableRepository.findByUserId` methods. Use entity-specific service helpers such as `requireOwnedSubject(id, userId)` that throw the shared not-found exception when the scoped query returns empty.

Replace global `findById`, `existsById`, and `deleteById` paths used for request targets. Do not fetch all rows and filter them in Java. Repository methods inherited from `JpaRepository` may still exist, but request services must not use them to bypass scope.

Review custom queries as well as CRUD methods. In particular, keep `/teachers/freeClassTeachers` and `/teachers/actualHours` scoped, and verify that joins/projections cannot expose another user's teachers through inconsistent legacy group or subject-limit references. A scoped root query alone does not authorize every association serialized into a response; audit nested DTO mappings alongside plan 02.

### 3. Define lesson queries once and use them consistently

Add `LessonRepository.findAllAccessibleByUserId(userId)` and `findAccessibleById(id, userId)`. Both must implement the same predicate. The following is the intended JPQL shape for a single lookup; the list query omits only the `l.id` condition:

```sql
select l from Lesson l
join l.group g
join l.teacher teacher
join l.subject subject
left join l.room room
left join l.timeTable timetable
where l.id = :id
  and g.user.id = :userId
  and teacher.user.id = :userId
  and subject.user.id = :userId
  and (room.id is null or room.user.id = :userId)
  and (timetable.id is null or timetable.user.id = :userId)
```

The `left join` clauses are intentional: standalone lessons and lessons without a room are valid. An attached lesson whose timetable and group have different owners must be inaccessible to both users, rather than being authorized by either relationship independently. Rows with missing required owners are inaccessible as well.

Use these queries in every `LessonService` list/read/update/delete path. During create/update, resolve all supplied associations within the user's scope as described in plan 02 and check teacher-subject compatibility against persisted relationships. For an attached lesson updated through `/lessons`, preserve its existing timetable association because the current lesson DTO does not expose a timetable field.

`TimeTableService.getForUser()` maps the parent's lesson collection directly, so fixing `LessonService` alone is insufficient. Validate that collection before mapping and apply the same ownership rules. If legacy inconsistent children are detected, fail the aggregate read with a neutral error and report the inconsistency internally; never serialize the foreign child data or silently return a partially editable timetable.

### 4. Update managed entities within a transaction

Make mutation service entry points transactional. For reads that map lazy associations, keep loading and DTO mapping within a read-only transaction. Use this sequence for updates:

1. Validate the request structure and required target ID.
2. Resolve the authenticated user and load the owned target once.
3. Resolve requested references and verify nested IDs belong to the loaded parent.
4. Apply only allowed changes to the managed target.
5. Flush through transaction completion and map the response while the persistence context is available.

For example, a subject update should follow this structure; names of the new exception/accessor are illustrative:

```java
@Transactional
public SubjectDto update(SubjectDto dto) {
    validateIdIsNotNull(dto);
    validateSubjectDto(dto);
    Long userId = currentUser.requireUserId();
    Subject subject = subjectRepository.findByIdAndUserId(dto.getId(), userId)
        .orElseThrow(ResourceNotFoundException::new);
    subject.setName(dto.getName()); // Apply remaining allowed fields explicitly.
    return subjectMapper.subjectToDto(subject);
}
```

Use explicit setters or a MapStruct `@MappingTarget` update method with an explicit allowlist. Never overwrite `id`, `user`, `createdDate`, or associations directly from a detached DTO graph. Let auditing maintain modification timestamps. Merely adding a scoped `exists` check before the current mapper/save sequence does not preserve these invariants.

For teacher/group/room limits, reconcile child collections from the authorized parent. Validate existing child IDs against that parent's collection before mutation; create new children without client-supplied persistent IDs. In `TeacherService`, run `deleteByTeacherLimits` only with limits obtained from the owned teacher, after all authorization/reference checks pass.

Creation also needs protection against merge-by-ID: reject non-null IDs for new root objects and new nested records, or explicitly support only authorized existing references where the contract permits them. Setting the current user on a DTO-mapped entity does not make an arbitrary existing ID safe to save.

### 5. Protect timetable aggregate changes and deletion

For timetable updates, load by `(dto.id, currentUserId)` before touching the lesson collection. Preserve the loaded owner instead of calling `setUser(currentUser)` on a replacement graph.

- An existing nested lesson ID must belong to the loaded timetable and satisfy the lesson ownership rule. Another timetable's lesson, including a same-user standalone lesson, cannot be adopted implicitly through this endpoint.
- A new nested lesson has no ID and uses references resolved within the current user's scope.
- Validate the complete request before applying collection changes. Maintain both `timeTable.lessons` and `lesson.timeTable`; resolve time slots on update as well as create.
- Choose explicit deletion of removed lessons or a reviewed `orphanRemoval` mapping. Keep that lifecycle decision consistent with the aggregate fix identified in the backend review; do not leave detached lessons unintentionally.

For deletion, first load the owned parent, then validate its dependent graph, and only then delete dependent records and the parent in one transaction. `TimeTableService.delete` must never invoke `lessonRepository.deleteAllByTimeTableId(id)` for an unauthorized ID. Prefer a bulk delete that also constrains the parent owner, such as `deleteAllByTimeTableIdAndOwnerId`, in addition to the initial owned lookup. Its implementation may use an explicit query; do not assume `Lesson` has a direct owner field.

Apply the same ordering to other resource deletions and dependent cleanup. Delete the loaded managed entity rather than reintroducing a global ID lookup. Foreign target requests must trigger no dependent delete and leave audit fields and relationships unchanged.

### 6. Add a dedicated not-found response

Introduce `ResourceNotFoundException` for failed owned lookups and a specific handler in `GlobalExceptionHandler` returning 404 with a consistent neutral body. Use it for all seven resource types, including shift intersections, rather than changing every `*ProcessingException` to 404; some processing failures can have other meanings.

The handler must take precedence over the generic `Throwable` handler. Keep DTO validation errors as 400. Reuse the same missing/foreign-reference policy in plan 02 so nested references do not reveal object existence through different error messages. Broader error-format changes can follow separately; the 404 behavior is part of this fix.

### 7. Audit existing data before enabling the ownership rule

Prepare a read-only audit for lessons whose timetable/group/teacher/subject/room owners disagree, required owner links are absent, or nested limits reference another user's resources. Include lessons with no timetable; they are valid only when all required relationships have one consistent owner.

Do not infer ownership from whichever user first requests a record, and do not automatically reassign or delete inconsistent data. Repair it using an explicitly reviewed mapping or quarantine it from request access. Audit timetable collections as well as direct lesson queries so invalid children cannot bypass the rule through parent serialization or bulk deletion.

The proposed lesson rule requires no new `lesson.user_id` column. If product requirements later allow shared resources or ownership independent of groups/timetables, design an explicit owner and migration before changing the predicate. Database constraints/indexes may strengthen the fix, but application authorization must work independently of the later indexing plan.

## Verification plan

Create two users, A and B, with distinct subjects, teachers, rooms, groups, shift intersections, timetables, nested limits, attached lessons, and standalone lessons. Use a PostgreSQL test database with Flyway migrations and HTTP integration tests through the actual security configuration. Obtain valid credentials for each user; never accept a user ID parameter as a substitute for authentication. Disable unrelated scheduled jobs in the test profile.

| Scenario | Expected result |
|---|---|
| A lists each resource, including lessons and teacher projections | Only A's accessible data appears; no B IDs or nested data appear. |
| A reads B's subject/teacher/room/group/lesson by ID | 404 with the same contract as an unused ID. |
| A sends a valid update containing B's target ID | 404; B's scalar fields, owner, timestamps, limits, and relationships remain unchanged. |
| A deletes B's resource, especially a timetable with lessons | 404; parent and all dependent rows remain unchanged. |
| A creates with B's existing root or nested ID | Rejected without merging into B's records. |
| A updates an owned aggregate using B's child ID or another parent's child ID | Entire request rejected; no child is moved, overwritten, or deleted. |
| A supplies owned references plus one foreign reference | Entire create/update fails without partial writes, as required by plan 02. |
| A accesses own attached/standalone lessons, with and without a room | Valid operations succeed; updates preserve owner and existing parent association. |
| A or B accesses a legacy lesson with mismatched owners | Direct access fails and lists omit it; timetable reads do not serialize inconsistent children. |
| An operation fails after dependent changes have started | Transaction rolls back both parent and child changes. |
| A performs ordinary CRUD on consistent owned data | Existing success statuses and DTO shapes remain valid; deletes still return 204. |

Exercise only routes that exist: shifts have list/create/update/delete; timetable retrieval is by current user. Also verify unauthenticated calls are rejected by the security chain without reaching mutation code.

Add focused service tests asserting that unauthorized teacher/timetable updates and deletes never call dependent delete methods. For database assertions after rejected writes, flush/clear the persistence context and reload in a separate transaction so cached entities cannot hide mutations or rollback failures. Check both users' records, not just the HTTP status.

The review records an unreliable existing test suite. Reconcile stale tests and run a clean build (`mvn clean test`) before treating the suite as a release gate. A focused authorization test run is useful during development but does not replace the clean build; report unrelated failures explicitly.

## Delivery order and acceptance criteria

1. Add the current-user accessor, owned root queries, lesson predicates, and shared 404 handling.
2. Convert reads, updates, deletes, and dependent operations to the owned service flow; preserve managed entities and nested-parent checks.
3. Complete plan 02 for every create/update/fitness-check reference path before declaring the vulnerability closed.
4. Audit and resolve or quarantine inconsistent existing graphs; verify aggregate reads and cleanup behavior.
5. Run the two-user integration matrix and clean test suite.

The fix is complete when A cannot list, retrieve, overwrite, adopt, or delete B's records through any affected endpoint or nested payload; missing and foreign targets share the 404 contract; rejected operations leave persistent state unchanged; and valid same-user operations still work. Review the final diff for remaining request-facing global ID reads, detached-entity saves, and dependent deletes that occur before authorization.
