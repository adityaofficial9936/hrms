# PeopleCore — Repository Development Instructions

## Project mission

Build a secure, maintainable, multi-tenant enterprise HRMS using Java, Spring Boot, PostgreSQL and React TypeScript.

## Mandatory reading

Before making changes, read:

- README.md
- IMPLEMENTATION_PLAN.md
- FEATURE_MATRIX.md
- PROGRESS.md
- Relevant files inside docs/
- Relevant architecture decision records

## Engineering rules

- Follow package-by-feature architecture.
- Preserve existing working functionality.
- Keep controllers thin and business logic in services or domain classes.
- Use DTOs instead of exposing persistence entities.
- Implement tenant isolation for every tenant-owned operation.
- Enforce authorization on the backend.
- Use Flyway migrations for database changes.
- Use BigDecimal for monetary values.
- Use transactions and concurrency controls for critical workflows.
- Implement explicit state transitions.
- Avoid duplicate operations through idempotency and database constraints.
- Never hardcode secrets.
- Never expose sensitive employee or payroll data in logs.
- Never use mock data as production functionality.
- Never mark untested features as completed.
- Do not invent statutory payroll rules.
- Do not introduce unnecessary dependencies or microservices.
- Maintain consistent frontend components and design patterns.

## Testing rules

- Write tests for new business logic.
- Test authorization and tenant isolation.
- Test failure cases and concurrent requests.
- Run relevant tests before reporting completion.
- Never disable failing tests to obtain a successful build.
- Report tests that could not be executed and explain why.

## Execution rules

- Work on the requested phase only.
- Inspect existing files before editing.
- Maintain backward compatibility where possible.
- Do not execute destructive database operations without approval.
- Do not deploy to production or incur external costs without approval.
- Ask for clarification when a decision materially affects security, privacy, compliance or irreversible operations.

## Completion report

At the end of every execution, report:

1. Features implemented.
2. Files created or modified.
3. Database migrations.
4. API endpoints.
5. Frontend pages.
6. Security controls.
7. Tests executed and actual results.
8. Known limitations.
9. External dependencies or blockers.
10. Recommended next phase.

Update FEATURE_MATRIX.md and PROGRESS.md before finishing.
