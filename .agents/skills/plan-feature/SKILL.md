---
name: plan-feature
description: Analyze a requested School Scheduler feature and produce an actionable implementation plan with acceptance criteria and verification steps. Use when asked to plan a feature or during implement-feature planning.
---

# Plan feature

Prepare a plan grounded in the current repository. For a standalone planning request, stop after presenting the plan. Write a plan file only when requested.

## Analyze

1. Check `git status --short` and read applicable `AGENTS.md` instructions. Preserve existing changes.
2. Inspect relevant controllers, services, repositories, DTOs, migrations, Angular components and API services as applicable. Read nearby tests and trace the existing flow. Cite paths or symbols for important findings.
3. Identify the requested behavior, users, inputs, outputs and failure cases. Separate confirmed facts from assumptions. Ask about unresolved decisions only when they materially affect the plan.
4. Assess affected API contracts, authorization and data ownership, persistence and migration needs, frontend compatibility and operational risks as relevant. Reuse existing patterns where suitable.

## Present the plan

- **Goal and scope** — describe the outcome and any important exclusions.
- **Acceptance criteria** — give observable success and failure conditions.
- **Implementation steps** — order changes by dependency and name relevant files or components. Explain significant design choices and dependencies.
- **Verification** — identify focused unit, integration and frontend tests as applicable. Use `$run-tests` conventions for commands and note Docker needs for PostgreSQL integration tests.
- **Risks and open questions** — list remaining decisions or assumptions and their impact.

Keep the plan proportional to the change. During `$implement-feature`, return the plan to the coordinator so authorized implementation can continue. For plan-only requests, leave code and Git state unchanged.
