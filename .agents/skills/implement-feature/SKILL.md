---
name: implement-feature
description: Implement a scoped School Scheduler feature from requirements through planning, code, tests and review. Use when asked to build a feature or run the feature development workflow.
---

# Implement feature

Deliver the requested behavior with evidence from tests and review. Follow `AGENTS.md` and any instructions in the affected directories.

## Workflow

1. **Inspect** — Check `git status --short`, the current branch and relevant code and tests. Identify existing changes and preserve them. Clarify material requirements only when the code and request cannot resolve them.
2. **Branch** — For a new feature, create and check out a descriptive feature branch from the current HEAD unless the user specifies a base or an existing feature branch. If the working tree contains unrelated changes, use an isolated worktree when practical and preserve the original tree. Avoid moving or overwriting user changes. Report the branch and base.
3. **Plan** — Use `$plan-feature` to trace the existing flow and state the behavior, acceptance criteria, affected components and verification steps. Keep the plan proportional to the task. Proceed with an authorized implementation unless a material decision or additional permission is needed.
4. **Implement** — Follow existing architecture and conventions. Make focused changes and add or update tests for the new behavior, including relevant failure cases.
5. **Verify** — Use `$run-tests` for focused tests during development. Before declaring completion, run the relevant full suites, including backend integration tests when applicable and available. If a check fails, diagnose, fix in-scope issues and rerun affected checks. Record environmental blockers and skipped checks.
6. **Review** — Use `$review-changes` on the feature diff, including new files. Request an independent read-only subagent review when delegation is authorized and available. Otherwise review directly and state the limitation. Address actionable findings and rerun affected tests.
7. **Summarize** — Check the final diff and Git status. Report behavior delivered, tests and results, review findings, and remaining risks. Update an existing project status document if the task calls for it.

## Git and delivery

Keep unrelated changes out of the feature diff. Do not commit, push, open a PR or merge without explicit user authorization for the action. When a commit is authorized, stage only feature files and review the staged diff first. If PR creation or merge is authorized, respect required checks and branch protections. Never force-push or discard user work to resolve a conflict.
