# Upgrade framework and dependencies

Priority: Low. Source: [Backend review](BACKEND_REVIEW.md).

- First restore the clean test baseline described in [the test-suite plan](15-test-suite-plan.md).
- At implementation time, select a supported Spring Boot release compatible with the intended Java runtime and follow its migration guide.
- Prefer Boot-managed dependency versions; review explicit pins and align Springdoc, JWT, Flyway, MapStruct, Mockito, and New Relic compatibility.
- Upgrade in reviewable steps, adjusting configuration and APIs as required.
- Run clean verification, PostgreSQL migration and authentication smoke tests; add dependency vulnerability scanning to CI with a remediation policy.

## Implementation steps

1. Record the current Java/Maven versions, effective dependency tree, test results, and runtime integrations. Resolve the stale-test failures before using the suite to assess upgrade regressions.
2. Choose the target release during implementation from official support and migration documentation. Keep Java 17 if compatible; treat a required JDK change as a separate, explicit deployment change.
3. Upgrade the Boot parent and remove unnecessary managed-version overrides. Align independently versioned libraries and annotation processors, including matching MapStruct runtime/processor versions.
4. Address migration requirements in focused steps: security DSL changes, JWT API changes if upgraded, Flyway/PostgreSQL support modules, and Mockito/JDK compatibility. Do not combine unrelated service refactors with the upgrade.
5. Run a clean package build to exercise Lombok/MapStruct generation and New Relic unpacking, then smoke-test the packaged application against PostgreSQL.
6. Add CI dependency scanning with actionable severity thresholds, an owner for findings, and time-limited documented exceptions.

## Acceptance criteria

- `mvn clean verify` passes on the deployment JDK and the packaged application starts successfully.
- Login/token verification, CORS, CRUD, generation, scheduled cleanup, and Flyway migrations pass smoke checks.
- Record selected versions and required deployment/configuration changes in the upgrade PR; avoid choosing versions solely because they are newest.
