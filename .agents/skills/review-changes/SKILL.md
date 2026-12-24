---
name: review-changes
description: Review a requested diff or set of repository changes for correctness, regressions, scope, secrets, and test coverage. Use for read-only code, configuration, and pull request reviews.
---

# Review changes

1. Identify the requested paths and comparison base. Use `git status --short`, `git diff`, and `git diff --cached` as applicable. Inspect untracked files within the requested scope. Read nearby code, callers, configuration, and tests when they affect the changed behavior.
2. Trace the changed behavior through its normal entry points and relevant error paths. Look for regressions, unintended scope, credential exposure, and missing tests for behavior the change introduces. If a diff may contain secrets, redact values before displaying it. Report a suspected secret by type and location only.
3. Keep the review read-only. Inspect source, tests, and existing results. Use read-only checks such as `git diff --check` when useful. Skip checks that require writing files, starting services, changing Git state, or accessing a live database.
4. Lead with actionable findings ordered by severity. Give each finding a `path:line` reference, the affected behavior and trigger, and a focused correction or regression test. If there are no findings, say so. State what was verified, which checks ran, and which conclusions or test results remain unverified.
