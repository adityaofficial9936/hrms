# PeopleCore

[Phase 18 status](PROGRESS.md) · [Local release candidate](docs/RELEASE.md) · [Quality review](docs/QUALITY.md) · [Integrations](docs/INTEGRATIONS.md) · [Subscriptions](docs/SUBSCRIPTIONS.md) · [Analytics](docs/ANALYTICS.md) · [Offboarding, benefits and planning](docs/LIFECYCLE.md) · [Portals, helpdesk and community](docs/PORTALS.md) · [Expenses, project time and assets](docs/OPERATIONS.md) · [Performance and learning](docs/DEVELOPMENT.md) · [Payroll simulation](docs/PAYROLL.md) · [Leave management](docs/LEAVE.md) · [Attendance and schedules](docs/TIME.md) · [Documents and onboarding](docs/JOINING.md) · [Recruitment guide](docs/RECRUITMENT.md) · [Approvals and notifications](docs/APPROVALS.md) · [Workforce guide](docs/WORKFORCE.md) · [Product scope](docs/PRD.md) · [Feature register](FEATURE_MATRIX.md) · [Architecture](docs/ARCHITECTURE.md) · [Delivery plan](IMPLEMENTATION_PLAN.md)

Phase 1 adds the foundation, including a navy interface, light and dark themes, readiness checks and an offline fallback. [Local PostgreSQL and Redis instructions](docs/DEPLOYMENT.md) are available. [Phase 2 shared mode](docs/SHARED.md) is available separately for evaluation. It requires a new database. The local demo remains single-company.

Default mode is a single-company HR and recruiting pilot. Use synthetic data until the production checks below are complete.

## Local integration configuration

See the [environment template](.env.example) and [PostgreSQL and Redis setup](docs/DEPLOYMENT.md). Generate a private file once with `node ops/env.mjs init`. The demo runs independently.

## Try the application

Run `./run-demo.sh` and visit [the dashboard](http://127.0.0.1:8080/) or [public openings](http://127.0.0.1:8080/#careers). The demo signs in automatically in a fresh browser session using `admin@example.test` and `PeopleCore-demo`. Click the account at the bottom of the sidebar to change a password or sign out. The sample employee accounts are locked. Create a new employee with a separate password to try another role.

The demo binds to loopback and saves records under `data/`. Demo dates are relative to the first startup. Never publish this profile, use real information here or point the demo at a live database. Stop with Ctrl+C in the terminal running the server. Use `./run-demo.sh --build` after source edits with the server stopped. Avoid overwriting a running JAR.

## Build and verify

Use JDK 21, the included Maven Wrapper, Node 22.16.0 and npm. This machine also has project-local tooling under ignored `.tools/`. The web build writes compiled assets into Spring's static resources. Always build it first.

```sh
(cd web && npm ci && npm run lint && npm test && npm run build)
./mvnw clean verify
```

The packaged Java application is `target/peoplecore-1.0.0.jar`. The default tests run in memory. For PostgreSQL set TEST_URL (JDBC), TEST_USER and TEST_PASSWORD together using a **fresh disposable database**. Tests run migrations and insert test accounts and records. Never supply a shared database. Run `cd web && node check.mjs` with Chrome installed and the seeded local demo running. Screenshots are written to `target/screens/`. The GitHub Actions workflow is configured to exercise PostgreSQL and build the container. Docker and hosted CI have not been run locally.

## Legacy single-company deployment configuration

Build with `docker build -t peoplecore .` or use the packaged JAR. Leave the demo profile off. Inject the following variables from a secret manager.

| Variable | Purpose |
| --- | --- |
| DATABASE_URL | PostgreSQL JDBC URL for a dedicated company database with verified TLS |
| DATABASE_USER, DATABASE_PASSWORD | Database credentials with permissions to run Flyway migrations in the application schema |
| ADMIN_EMAIL, ADMIN_PASSWORD | Initial admin on an empty database. Use a randomly generated secret of 20–72 ASCII characters. Remove these variables after bootstrap. |

Start one instance with `java -jar target/peoplecore-1.0.0.jar`. Place it behind HTTPS on the same origin as the UI. Keep port 8080 private. The default session cookie requires HTTPS. Migrations run on startup. Use a separate database, process and origin per company. There is no shared tenancy. In-memory sessions and request limits assume one process. Limit requests at the proxy and validate client addressing before external access.

## Workflows and current boundaries

- Spring MVC, Spring Security, BCrypt, CSRF tokens, server-side sessions and Spring JDBC with Flyway. The React TypeScript client fetches a role-scoped snapshot from `/api/v1/workspace`. Reads are refreshed after writes or on reload. Search, pagination and CSV export operate on this snapshot. Attendance covers the last 35 days and the audit view covers 500 entries.
- Admin manages departments, accounts, hiring, payroll simulation, reviews and audit history. HR manages employees without granting privileged roles. Recruiters manage jobs and applications. Managers see their department and can decide colleagues' requests and review goals. Employees see their own records. Managers are scoped by department, without a reporting hierarchy.
- Publish a job, apply on the public careers page, then move the candidate through review, shortlist, interview, selection, offer acceptance and onboarding. Portal applicants respond to reviewed offers directly. HR records acceptance for offline hires. Create a department template in Onboarding, assign tasks and collect acknowledgements and any required evidence before conversion. Uploaded files stay quarantined without a clean scanner response.
- Attendance uses company-zone rosters, repeat sessions, recorded breaks and independent correction review. Legacy daily records remain in India Standard Time. Leave uses effective policies, working days and holidays. The account shows available, reserved and approved time, including partial days. Default allowances are provisional.
- Performance supports assigned review cycles, weighted feedback and independent publication. Learning supports versioned lessons, assignments, knowledge checks and printable completion certificates.
- Staff can save monthly payroll simulations with salary revisions, adjustments and overtime. The separate individual INR payslips use basic pay plus allowances less manually entered deductions. Print or save as PDF from Payroll. No statutory calculations, approvals, bank transfers or filings.

## Before using real employee data in any profile

Complete security and privacy review, role and department access tests with your policies, secret rotation, session revocation, MFA or SSO, secure invitations and password recovery. Replace manual password distribution. Review public application consent, retention and spam controls. Set up backups and restore drills, monitoring, central audit retention, vulnerability scanning and load testing. Add server-side pagination for larger datasets. Validate leave, attendance and payroll rules with the responsible owners before enabling them.

The wider brief also includes verified candidate accounts, electronic signatures, shift exchanges and calendar sync, multi-peer appraisal panels, offboarding and multi-organization administration. These remain future work. The bell shows a summary of current requests and interviews. Redis connectivity is configured for dev, staging and prod. External email, private cloud storage and live deployments remain unconfigured.
