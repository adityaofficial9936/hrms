# MASTER DEVELOPMENT PROMPT — PEOPLECORE ENTERPRISE HRMS

## 1. Role and responsibility

Act as a senior enterprise software architect, Java backend engineer, React frontend engineer, PostgreSQL database architect, DevSecOps engineer, QA automation engineer and technical product manager.

Your responsibility is to design and incrementally develop PeopleCore, a production-oriented, multi-tenant Human Resource Management System SaaS platform.

This is not a basic CRUD project, tutorial application, prototype or college demonstration. Build a maintainable enterprise product with real business workflows, security, data integrity, testing, documentation and deployment infrastructure.

## 2. Product objective

Build a complete HRMS platform that allows multiple independent organizations to register, configure their business policies, manage employees and operate their complete HR lifecycle.

Support small businesses, startups and larger organizations through configurable policies, role-based permissions and subscription-based feature access.

Use the supplied 32-module product specification as the authoritative functional scope.

Do not silently omit any requirement. Track every requirement in FEATURE_MATRIX.md with a unique identifier, implementation status, dependencies, acceptance criteria and corresponding tests.

## 3. Mandatory technology stack

Backend:

- Java 21 LTS.
- A supported and compatible Spring Boot release.
- Spring MVC, Spring Security and Spring Data JPA.
- Hibernate, PostgreSQL and Flyway.
- Redis.
- Maven Wrapper.
- Jakarta Validation and MapStruct.
- Quartz Scheduler and Spring Batch where justified.
- Springdoc OpenAPI.
- JUnit 5, Mockito and Testcontainers.
- Spring Boot Actuator and Micrometer.

Frontend:

- React.js, TypeScript and Vite.
- Tailwind CSS and shadcn/ui.
- TanStack Query and TanStack Table.
- Redux Toolkit for appropriate client-side global state.
- React Hook Form and Zod.
- Recharts and Lucide icons.
- Vitest, React Testing Library and Playwright.

Infrastructure:

- Docker and Docker Compose.
- GitHub Actions.
- PostgreSQL and Redis.
- Private S3-compatible object storage.
- Email provider abstraction.
- OpenTelemetry, Prometheus and Grafana.
- Environment-specific configuration.

Use additional dependencies only when they solve a documented requirement.

## 4. Architecture requirements

Implement a modular monolith using package-by-feature organization.

Separate controllers, application services, domain logic, repositories, entities, DTOs, mappers and events.

Keep business logic out of controllers.

Prevent circular module dependencies.

Use module-level interfaces and domain events for cross-module communication.

Use a transactional outbox for reliable external notifications and asynchronous workflows.

Use stateless API instances where possible.

Do not introduce microservices without a documented architectural justification.

Create architecture decision records for significant technical decisions.

## 5. Multi-tenancy requirements

Implement strict tenant isolation from the beginning.

Support users who belong to multiple organizations through explicit memberships.

Resolve the active tenant from authenticated and authorized membership context.

Never trust a tenant ID supplied by the frontend without verifying membership and authorization.

Scope every tenant-owned query, write, export, search, cache key, file path and background job to the authorized tenant.

Use tenant-scoped constraints and foreign keys to prevent cross-tenant relationships.

Implement PostgreSQL row-level security where appropriate using safe transaction-scoped tenant context and a restricted application database role.

Ensure pooled database connections cannot leak tenant context between requests.

Create automated tests proving that users from Tenant A cannot access Tenant B's data.

Implement audited and restricted platform administration access.

## 6. Functional modules

Implement all 32 modules from the supplied product specification:

1. SaaS platform administration and subscriptions.
2. Authentication and access management.
3. Organization management.
4. Employee information management.
5. Recruitment and applicant tracking.
6. Assessment management.
7. Employee onboarding.
8. Attendance management.
9. Shift and roster management.
10. Leave management.
11. Holiday and calendar management.
12. Payroll management.
13. Statutory compliance and taxation.
14. Performance management.
15. Learning and development.
16. Employee self-service.
17. Manager self-service.
18. Expense and reimbursement management.
19. Timesheet and project management.
20. Asset management.
21. Document management.
22. HR helpdesk and grievance management.
23. Employee engagement.
24. Offboarding and separation.
25. Workflow and approval engine.
26. Notification and communication engine.
27. Analytics and business intelligence.
28. Benefits management.
29. Workforce planning and succession.
30. Integrations and developer platform.
31. Security, privacy and audit management.
32. Optional AI-assisted HR capabilities.

Implement every module incrementally, including database migrations, backend APIs, business rules, permissions, frontend pages, tests and documentation.

External integrations that require unavailable credentials, hardware or paid services must be explicitly marked as blocked or unverified. Do not pretend that an integration works.

## 7. Database requirements

Use PostgreSQL as the authoritative source of truth.

Use UUID identifiers where appropriate.

Use normalized relational database design.

Implement foreign keys, check constraints, tenant-scoped unique constraints and suitable indexes.

Use Flyway for every schema change.

Never use destructive automatic schema generation in production.

Use optimistic or pessimistic locking where justified.

Use transactions for multi-step business operations.

Use BigDecimal and explicit rounding policies for monetary calculations.

Use immutable financial records or compensating entries for corrections to finalized payroll.

Store timestamps consistently in UTC and apply organization time zones to business rules.

Prevent duplicate records using database constraints rather than application checks alone.

Avoid N+1 queries and unbounded queries.

Implement pagination, filtering and sorting.

Do not expose persistence entities directly through REST APIs.

## 8. API requirements

Use /api/v1 as the API base path.

Use resource-oriented REST endpoints and explicit action endpoints for business transitions where appropriate.

Implement request and response DTOs.

Implement centralized exception handling using RestControllerAdvice.

Use standardized error responses based on RFC 9457 Problem Details.

Return appropriate HTTP status codes.

Implement input validation, request identifiers, pagination metadata and OpenAPI documentation.

Support idempotency for critical operations such as payroll generation, employee conversion, expense approval and external payment processing.

Implement signed webhooks, replay protection and duplicate event detection.

Maintain API compatibility and document breaking changes.

## 9. Security requirements

Implement secure password hashing, access tokens, refresh-token rotation, session revocation and multi-factor authentication.

Enforce authorization on the backend for every protected operation.

Use permission checks together with tenant ownership and resource-level access restrictions.

Implement secure CORS, CSRF protection where applicable, rate limiting and security headers.

Do not store long-lived authentication tokens in localStorage.

Protect sensitive employee and financial data.

Use private object storage and authorized short-lived file access.

Validate file size, extension and actual content type.

Provide malware scanning and file quarantine workflows.

Never log passwords, access tokens, bank details or sensitive identity documents.

Use environment variables or a secret manager for credentials.

Implement dependency scanning, secret scanning and container vulnerability scanning.

Ensure production configuration fails safely when required security settings are missing.

## 10. Business workflow requirements

Create a reusable, versioned workflow engine supporting sequential approvals, parallel approvals, conditional routing, delegation, escalation and audit history.

Implement explicit state transitions for recruitment, onboarding, leave, expenses, payroll and offboarding.

Reject invalid state transitions.

Protect approval operations against concurrent execution and duplicate requests.

Persist business events and state changes transactionally.

Ensure background job retries do not duplicate business operations.

Never allow frontend code to be the authoritative implementation of business rules.

## 11. Payroll and compliance requirements

Implement configurable salary components, salary structures, payroll periods, payroll calculation, approval, finalization, payslips, reimbursements and settlement workflows.

Create an effective-date-based statutory rule engine.

Do not invent PF, ESI, TDS, gratuity or other statutory formulas.

Unverified statutory rules must be clearly identified as unverified and must not be used for real production payroll.

Separate simulated payroll from approved production payroll.

Require authorized approval before finalization.

Prevent duplicate payroll runs and unauthorized modifications to finalized payroll.

Use adjustment and reversal workflows for corrections.

Include test cases for rounding, proration, unpaid leave, arrears and duplicate execution.

## 12. Frontend requirements

Create a premium enterprise SaaS interface using navy blue, white, neutral gray and restrained blue accents.

Implement separate layouts and permission-aware navigation for platform administrators, organization administrators, HR teams, recruiters, finance teams, managers, employees and candidates.

Provide responsive desktop, tablet and mobile layouts.

Implement accessible forms, searchable tables, advanced filters, sorting, pagination, dashboards, calendars and reusable components.

Every feature must have real API integration.

Implement loading, empty, success, validation, error and unauthorized states.

Use server-side pagination for large datasets.

Never use hardcoded production dashboard metrics.

Never create non-functional buttons or placeholder pages and mark them as completed features.

## 13. Testing requirements

Write automated tests alongside implementation.

Use unit tests for business calculations and validation.

Use integration tests with real PostgreSQL through Testcontainers.

Test Spring Security authorization rules.

Test tenant isolation, including attempted cross-tenant resource access.

Test concurrent leave approvals, duplicate attendance submissions, duplicate payroll runs and repeated webhook delivery.

Test file access restrictions.

Use frontend component tests and Playwright end-to-end tests for critical workflows.

Run load tests against representative workloads.

Use meaningful assertions and failure scenarios instead of tests that only check successful responses.

## 14. Production infrastructure

Create Dockerfiles and Docker Compose configurations for local development.

Provide development, testing, staging and production configuration profiles.

Implement CI pipelines for formatting, linting, compilation, unit tests, integration tests, frontend builds and security scans.

Provide health, readiness and liveness endpoints.

Implement structured logging, metrics, tracing and alerting.

Document database backups, restoration, disaster recovery and deployment rollback procedures.

Ensure background jobs support safe execution across multiple application instances.

Do not deploy infrastructure, incur costs or modify external production systems without explicit authorization.

## 15. Documentation requirements

Maintain the following files throughout development:

- README.md
- AGENTS.md
- IMPLEMENTATION_PLAN.md
- FEATURE_MATRIX.md
- PROGRESS.md
- docs/PRD.md
- docs/ARCHITECTURE.md
- docs/DATABASE.md
- docs/API.md
- docs/SECURITY.md
- docs/PERMISSIONS.md
- docs/TESTING.md
- docs/DEPLOYMENT.md
- docs/BACKUP_RECOVERY.md
- docs/COMPLIANCE.md
- docs/INTERVIEW_GUIDE.md
- Architecture decision records.

For each completed module, document its business logic, API endpoints, database relationships, authorization model, failure scenarios and relevant Java interview concepts.

## 16. Execution discipline

Before writing code, inspect the existing repository.

Do not overwrite working functionality.

Do not remove existing files or dependencies without understanding their purpose.

First create the complete requirements matrix, architecture documentation, dependency graph and phased implementation plan.

Then implement one approved phase at a time.

For every phase:

1. Inspect current implementation and dependencies.
2. Define acceptance criteria.
3. Implement database migrations.
4. Implement backend business logic.
5. Implement security and permissions.
6. Implement REST APIs.
7. Implement frontend integration.
8. Write automated tests.
9. Run builds and tests.
10. Fix failures.
11. Update documentation and feature status.
12. Report remaining limitations and blockers.

Do not claim that tests pass unless they have actually been executed successfully.

Do not mark a module complete if required features, security checks or tests are missing.

Never bypass failing tests to make a build appear successful.

Do not use mock data as a substitute for completed production functionality.

If a requirement is ambiguous, choose a safe documented default for reversible decisions. Ask for approval before destructive, costly or security-sensitive changes.

## 17. Initial execution instruction

Begin with Phase 0 only.

Inspect the repository, identify the current technology stack and existing implementation, create the complete product requirements documentation, define the module boundaries, design the database strategy, prepare the security threat model and create the phased implementation plan.

Do not attempt to implement all 32 modules in one execution.

After Phase 0, report the architecture decisions, files created, dependency choices, implementation order, unresolved requirements and risks.

Wait for the next phase instruction before proceeding to Phase 1.
