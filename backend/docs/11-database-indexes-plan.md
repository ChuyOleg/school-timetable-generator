# Index ownership and cleanup queries

Priority: Medium. Source: [Backend review](BACKEND_REVIEW.md).

- Inventory ownership filters, cleanup predicates, and lesson/association joins; check existing primary-key and unique indexes first.
- Add a new Flyway migration for missing `user_id`, cleanup-date, and frequently joined foreign-key indexes; leave applied migrations unchanged.
- Choose composite indexes only where actual query predicates justify them, avoiding redundant indexes.
- Compare `EXPLAIN ANALYZE` plans on representative PostgreSQL data and check write overhead.
- Verify migration succeeds on both an existing database and a fresh installation.

## Candidate indexes and selection

- Ownership: check `subject.user_id`, `room.user_id`, `teacher.user_id`, and `class_group.user_id`. Existing unique indexes beginning with name/grade/teacher do not necessarily serve user-only filtering efficiently.
- Existing coverage: `time_table.user_id` is already unique; shift-intersection unique indexes already begin with `user_id`. Avoid adding equivalent indexes there.
- Cleanup: evaluate `time_table.modified_date` and either separate or composite `(user_id, modified_date)` indexes for base-entity cleanup queries, using their actual selectivity.
- Associations: inspect `lesson.time_table_id`, other lesson foreign keys, limit-table parent keys, and `teacher_subject.subject_id`. The teacher-subject primary key already covers its leading teacher ID.

## Implementation steps

1. Capture representative query plans and timings before adding indexes, including the ownership joins introduced by the authorization fix.
2. Add the smallest justified set in a new migration after the existing sequence. Include clear names that identify table and indexed columns.
3. Review table size and acceptable deployment locks. If concurrent index creation is needed, configure that migration outside a transaction and document failure recovery.
4. Re-run plans after loading realistic data and refreshing statistics. A sequential scan on a tiny table is not itself evidence that the index failed.

## Acceptance criteria

- Targeted queries improve on representative data without redundant indexes or disproportionate insert/update overhead.
- Fresh and upgrade migrations succeed, and schema validation remains clean.
