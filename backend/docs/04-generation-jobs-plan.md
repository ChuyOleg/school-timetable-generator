# Run timetable generation as bounded jobs

Priority: High. Source: [Backend review](BACKEND_REVIEW.md).

- Replace synchronous `GET /timetables/generate` with POST returning 202 and a job ID; provide owned status, result, and cancellation endpoints.
- Use a bounded executor and queue, with global capacity and per-user active-job limits; reject excess submissions explicitly.
- Capture user ID and input snapshots before dispatch. Keep mutable algorithm state isolated per job, including existing static counters.
- Enforce deadlines and cooperative cancellation inside the generation loop; record failures and define restart/retention behavior.
- Verify capacity limits, cross-user isolation, cancellation, timeout, and servlet responsiveness under load.

## Implementation steps

1. Add a generation-job service with states `QUEUED`, `RUNNING`, `SUCCEEDED`, `FAILED`, `CANCELLED`, and `TIMED_OUT`. Store owner ID, timestamps, result reference, and a safe failure reason.
2. Use routes under the existing timetable API prefix: POST `/generation-jobs`, GET `/generation-jobs/{id}`, and DELETE `/generation-jobs/{id}` for cancellation. The POST response includes a status URL; polling a completed job exposes its result.
3. Atomically enforce per-user limits while submitting to a bounded executor. Return 429 for the user's limit and 503 for exhausted service capacity; make limits configurable.
4. Move input loading into a short transaction and computation outside it. Pass explicit user/job context to workers instead of depending on the request thread's security context.
5. Check cancellation and deadlines between generations and during expensive batches. Ensure every terminal path releases capacity and cannot publish a result after cancellation.
6. For an initial single-instance design, keep a bounded in-memory job registry and document that restart loses jobs. Use persistent jobs before multi-instance deployment; expire old results in either design.

## Acceptance criteria

- Submission returns promptly even while workers are busy, and queue growth stays bounded.
- Concurrent jobs have isolated state; users cannot inspect or cancel each other's jobs.
- Coordinate frontend polling and removal of the old synchronous GET route. Implement [input snapshots](05-fitness-database-access-plan.md) first.
