# Validate referenced entity ownership

Priority: Critical. Source: [Backend review](BACKEND_REVIEW.md).

- Use write DTOs containing reference IDs instead of nested entity graphs; retain read DTOs for responses.
- Resolve subjects, teachers, rooms, groups, and parent timetables within the authenticated user's scope, preferably in batches.
- Validate teacher-subject compatibility from persisted relationships. Resolve shared time slots against the allowed catalog.
- Apply the same resolution to create, update, timetable, and fitness-check inputs before processing.
- Verify that foreign or missing references reject the entire operation without partial writes.

## Implementation steps

1. Inventory associations in lesson, teacher, group, room, and timetable write requests, including nested limits and optional secondary teachers/rooms.
2. Introduce dedicated create/update DTOs, for example lesson fields `teacherId`, `subjectId`, `groupId`, `roomId`, and `timeSlotId`. Ignore or reject client-supplied ownership/audit fields.
3. Add service-level reference resolvers. Collect distinct IDs, fetch owned records by ID set and user ID, then compare requested and resolved sets before mapping.
4. Populate associations with resolved entities inside the transaction. Reject unknown IDs rather than allowing mapper-created entity stubs to reach persistence.
5. Coordinate the payload change with API documentation and frontend callers; keep response DTOs unchanged where possible.

## Acceptance criteria

- A mixed request containing valid local IDs and one foreign ID fails atomically.
- Optional absent references remain valid; supplied invalid references never silently become null.
- Teacher-subject validation uses database relationships rather than relationships claimed by the client.
