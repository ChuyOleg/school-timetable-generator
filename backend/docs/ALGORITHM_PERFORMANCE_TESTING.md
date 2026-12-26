# Algorithm performance testing

## Goal

Measure each timetable generation by latency, CPU, allocation/GC, database queries, and solution quality (best fitness and generations).

## Scenarios

| Scenario | Dataset | Purpose |
|---|---|---|
| Small | 2 groups, 5 teachers, 5 rooms | Regression baseline |
| Typical | Real expected school data | Release acceptance |
| Large | 2–3× expected groups/teachers/lessons | Capacity limit |
| Concurrent | 2–5 simultaneous generations | Thread, DB-pool and isolation behavior |

Use a fixed random seed for comparable runs; repeat each scenario at least 10 times. Record median, p95, max, best fitness, and generation count.

## Measurement plan

1. **End-to-end:** call `GET /timetables/generate` with an authenticated user; measure HTTP latency and error rate.
2. **Algorithm-only:** benchmark `EvolutionaryAlgorithm.generate()` with repositories replaced by preloaded in-memory data. This isolates CPU/allocation from PostgreSQL.
3. **Database:** enable Hibernate statistics or datasource-proxy temporarily; count SQL statements per generation. The current fitness function must not execute one query per individual.
4. **Profiling:** run Java Flight Recorder (JFR) to identify CPU hot methods, allocations, GC pauses, lock contention, and SQL time.

## Ready-to-run commands

```powershell
# Build the application artifact
mvn -DskipTests package

# Run with a 5-minute Java Flight Recorder capture
java '-XX:StartFlightRecording=filename=algorithm.jfr,duration=5m,settings=profile' -jar target/school-generator-api.jar

# Inspect the capture in Java Mission Control
jmc algorithm.jfr

# Simple concurrent HTTP load (install k6 separately)
k6 run --vus 3 --duration 2m generate-load.js
```

`generate-load.js`:

```javascript
import http from 'k6/http';

export default function () {
  http.get(`${__ENV.BASE_URL}/timetables/generate`, {
    headers: { Authorization: `Bearer ${__ENV.JWT}` },
    timeout: '5m',
  });
}
```

## Acceptance thresholds

Set these from the typical-dataset baseline, then enforce them in CI:

- p95 generation latency within the agreed UX limit;
- no timeout, out-of-memory error, or connection-pool exhaustion;
- SQL count remains constant when only generation count grows;
- p95 heap/GC pauses do not grow disproportionately with dataset size;
- median best-fitness does not regress beyond an agreed tolerance.

## Instrumentation to add

- Micrometer timers: total generation, population creation, selection, crossover, mutation, fitness, persistence.
- Counters: evaluated individuals, generations, executed/skipped fitness steps, SQL queries.
- Tags: dataset size, population size, generation cap; never tag by user ID.
- Emit one structured summary per generation request, not per individual.

## Recommended optimisation experiment order

1. Preload shift intersections and authenticated-user data once per generation.
2. Profile again; optimize the slowest fitness step only.
3. Replace DTO/collection churn in hot loops if JFR shows high allocation.
4. Test controlled parallel fitness evaluation only after removing shared `StaticContext` and database/security-context access from scoring.

## JMH note

Use JMH only for pure methods (fitness steps, crossover, mutation). Do not benchmark the Spring controller or database with JMH; use HTTP load testing and JFR for those.
