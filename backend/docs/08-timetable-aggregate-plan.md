# Persist timetable lessons as an aggregate

Priority: Medium. Source: [Backend review](BACKEND_REVIEW.md).

- Define timetable-owned lesson lifecycle and enable `orphanRemoval` for those lessons; preserve any supported standalone-lesson behavior.
- Add association helpers that maintain both `TimeTable.lessons` and `Lesson.timeTable`.
- Reconcile incoming lessons against the owned, managed collection: update retained lessons, add new ones, and remove omitted ones. Reject foreign lesson IDs.
- Resolve time slots and all domain references consistently during both create and update.
- Verify after flush/reload that removed lessons disappear, retained lessons stay linked, and invalid references roll back the update.

## Implementation steps

1. Confirm that removing a lesson from a timetable means deleting it, rather than converting it to a standalone lesson. With that contract, enable orphan removal on `TimeTable.lessons`.
2. Introduce `addLesson`/`removeLesson` helpers that synchronize the parent collection and child reference. Ensure entity equality/hash code does not depend on mutable associations used inside the lesson set.
3. In a transactional update, load the owned timetable and existing lessons. Match supplied IDs only against those children; create records for new lessons and reject IDs belonging elsewhere.
4. Mutate the managed collection in place. Resolve all time-slot IDs in a batch for both create and update, rejecting unknown values before assigning them.
5. Keep root deletion consistent with the database cascade and remove redundant manual child deletion only after verifying both JPA and native cleanup paths.

## Acceptance criteria

- Adding, editing, removing, and clearing lessons produces the expected rows after commit and reload.
- Existing lesson IDs remain stable; foreign IDs cannot move lessons between timetables.
- Invalid slots/references leave the original aggregate intact.
