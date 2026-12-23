# PeopleCore delivery status · 23 December 2026

**Phase 18 local release rehearsal recorded. Production release remains blocked.**

## Step 19 · Development workspace provisioning

Provisioned one approved workspace on Neon development. Verified the active company, administrator membership, pending account verification and security event before commit. No activation email was requested. No migration, API, page or production changes.

## Step 18 · Neon development startup

Started the shared application on loopback port 8081. Flyway validated all 37 migrations without applying changes. Readiness and liveness returned UP, the frontend served the PeopleCore title and the demo on 8080 remained ready. PostgreSQL 18.7 compatibility warning persists. Authentication, tenant provisioning and outbound email were not tested. No API, schema or page changes.

## Step 17 · Neon development launcher preparation

SMTP follow-up · Offline settings validation passed after separating SMTP_USER from SMTP_FROM. Both authentication and notification messages used the configured sender in local mocked delivery. Nine Node tests, 57 active Maven tests and 24 separate shared tests passed. Live SMTP and Neon startup remain pending. No schema, API or page changes.

Prepared a loopback shared launcher, isolated JAR, validation-only Flyway strategy, configuration tests and CI checks. No new SQL, routes or screens. No remote startup or mail delivery. Dedicated development owner and SMTP credentials are required. See [launcher instructions](docs/SHARED.md).

Offline Maven verification passed 57 active tests, with 72 skipped (shared and container cases). All eight Node tests passed. The local PostgreSQL drill rejected V36 without applying V37. With V37 already installed, readiness and liveness returned UP and anonymous workspace access returned 401. Live Neon readiness and SMTP remain unverified.

## Neon development · V37 applied

Step 16 applied only V37 on the approved development branch. Flyway committed the migration and validated all 37 migrations. Effective privileges checked as peoplecore_app changed from 26 to 0 table-wide UPDATE grants, 348 to 185 writable columns and 25 to 0 writable protected columns. Account password updates remain allowed. PostgreSQL 18.7 exceeds Flyway 11.7.2’s tested range. No production change, app cutover or live tenant workflow tests.

## Shared V37 · local rehearsal

Step 16 preparation used the local-only .tools/neon-step16 runner. A disposable V36 database passed owner and runtime preflight checks, V37 validation and repeat rejection. Effective writable columns changed from 348 to 185 and protected writable columns from 25 to zero. No Neon connection or remote migration occurred during preparation.

- Replaced 26 table-wide UPDATE grants with explicit write columns for peoplecore_app. Local UPDATE entries fell from 348 to 185. Shared account recovery retains accounts.password_hash. No API, frontend or standalone schema change.
- Native PostgreSQL 19 passed 24 shared tests, including Chrome, concurrent onboarding, MFA, recovery, tenant isolation and SQLSTATE 42501 denials. Standalone PostgreSQL passed 56 active tests, with 24 shared cases run separately and 48 container cases skipped. Java formatting passed.
- Local V36 upgrade retained the synthetic company. An extra tenant_id grant caused the intended migration failure and transactional rollback. After removing that test grant, V37 applied once, validated and was a no-op on rerun. Flyway 11.7.2 warns that PostgreSQL 19 exceeds its tested range.
- The previous release archive does not include V37.

## Neon development RLS inventory at V36

Read-only pg_tables check found 89 public tables. All 79 entries in SharedSecurity had RLS enabled. Nine control tables and flyway_schema_history had RLS disabled. A separate read-only pg_class check confirmed FORCE RLS on all 79 expected tables with no missing or extra entries. The read-only pg_policies inventory found exactly one isolated policy on each expected table, applicable to PUBLIC for ALL commands with tenant_id = active_company() for both USING and WITH CHECK. The approved role_table_grants query returned 200 direct table privileges on 87 table names for peoplecore_app, matching the migration table grants (87 SELECT, 85 INSERT, 26 UPDATE and 2 DELETE). DELETE applies to challenges and report_snapshots. A subsequent read-only column_privileges query returned 348 UPDATE entries across 43 table names. Of these, 273 came from 26 table-wide grants and 75 matched all explicit restrictions on 17 tables. The five-name sensitive UPDATE check found 26 entries. These covered tenant_id on 23 tables including login_sessions and memberships, password_hash on accounts and employees, and access_role on employees. No exact salary or basic_pay match appeared. This metadata does not test effective writes or differently named compensation fields. No payroll UPDATE entry appeared. The query did not distinguish schemas. Schema USAGE, inherited privileges and runtime behavior remain unverified. No database changes.

## Neon development migrations

Flyway applied and revalidated all 36 migrations on development only. Public schema is at V36. Flyway 11.7.2 warned that PostgreSQL 18.7 exceeds its tested range through PostgreSQL 17. No runtime tenant tests or app cutover in this step.

## Neon development role

Created the restricted peoplecore_app role on development only. Verified a TLS login, role flags and absence of neon_superuser membership. Branch credentials use separate NEON_DEV_DATABASE_* entries in the private .env. The active connection was left untouched. No migrations or table grants were performed in this step. Tenant isolation on Neon remains unverified.

## Neon configuration

Stored remote JDBC settings in the ignored .env and preserved the local password through LOCAL_DATABASE_PASSWORD for Compose and the development launcher. Static checks passed. Remote connectivity, Compose and migrations were not exercised.

## Integration configuration follow-up

- Expanded .env.example, generated a Git-ignored owner-only local .env and added ops/env.mjs, ops/env.test.mjs, CI coverage and setup documentation. PostgreSQL and Redis remain the development dependencies. Demo H2 stays independent.
- Four Node tests passed. Verified existing file preservation, permissions and Git exclusion. A disposable native PostgreSQL and Redis development boot returned readiness UP using the generated passwords. Stopped the test services. No new migration, API, permission or frontend page.
- Docker Compose unavailable locally. SMTP, private S3, live ClamAV and signed receiver credentials remain unconfigured. Cloudinary entries are reserved only. No external uploads, payments or AI. Production secret management and live provider approval remain open.

## Phase 18 evidence

[Candidate digest, rollout plan and Q01–Q16 register](docs/RELEASE.md)

- Packaged the tested ac2a0be binary with operational guidance and evidence in target/peoplecore-local-ac2a0be.zip. No schema, business API, permission or user interface change. No external deployment.
- Added ops/rehearse.py, ops/monitor.py, ops/test_rehearse.py, web/restore-check.mjs and CI checks. Four control tests passed, including competing restores, digest mismatch and probe failures. Browser script formatting passed.
- Two fresh H2 drills verified the same synthetic marker before and after candidate startup and after restoring the prior JAR and matched database. Both detected the stopped application. Recovery measured 10.25 and 9.07 seconds. All three live demo samples passed liveness and readiness with request IDs.
- Phase 17 results apply to the unchanged JAR. No new full Java suite run in P18. Independent reviews, coverage, production-scale load, PostgreSQL recovery, hosted CI, image and dependency scans, on-call delivery and provider verification remain open. The next work is resolving these gates before any separately approved staging rollout.

## Phase 17 evidence

[Quality review, test mapping and open risks](docs/QUALITY.md)

- Added a skip control, keyboard focus and mobile navigation improvements, browser accessibility checks and a repeatable four-session read test. Wired the checks into CI. No new business API, migration, role or page. Privacy workflows remain pending a policy decision.
- Initial npm audit reported two high findings in the test dependency chain. After upgrading jsdom and adding axe-core, the repeat audit reported zero. TypeScript, formatting, two Vitest tests and bundle passed.
- Clean H2 and native PostgreSQL each passed 56 active tests with 71 skips. The separate native shared database suite passed all 23 tests. Docker was unavailable for the 48 container cases. Java dependency, image and secret scans, manual accessibility review and production-scale testing remain open.
- Rehearsed the upgrade and matched-pair restore on separate pre-Phase 16 demo copies. Verified local backup copies in .tools/pre-phase17, restarted the packaged app and checked readiness UP and desktop, mobile and directory flows.
- All 15 existing standalone Chrome workflows passed. The packaged build passed keyboard and Cache Storage checks and returned no axe violations across nine states. The repeat H2 read test completed 240 measured requests without errors. Directory p95 was 5 ms and workspace p95 was 36 ms.

## Phase 16 evidence

[Integration guide](docs/INTEGRATIONS.md) · [API](docs/API.md)

- Added the integration package, security routing and startup checks, Integrations and Drafts screens, Reports summary, navigation, tests and CI checks. V35 adds status keys, probes and receipts. Shared V36 applies tenant isolation and administrator grants.
- Administrator-managed keys only read integration status. Synthetic signed events contain no employee data. Delivery remains disabled on the local demo. Drafts and summaries use templates without external AI.
- Java clean verify on H2 and standalone PostgreSQL each passed 56 of 127 with 71 skipped per run. Shared PostgreSQL separately passed 23 of 23. Docker-dependent coverage remains unverified. Tests covered authorization loss, expiration, revocation, tenant boundaries, receipt races, signature rejection and receiver failure.
- Frontend lint, two unit tests, build and Java formatting passed. Disposable Chrome checks verified key issuance, status, revocation, editable drafts and mobile width. Desktop, mobile and directory regression checks passed on both disposable and upgraded demos. Reports summary did not receive a dedicated browser test.
- Verified database and JAR copies in .tools/pre-phase16 before upgrading the existing demo to V35. Readiness returned UP. Chrome verified disabled delivery and the key and draft views. No live adapters, AI models or production credentials. Next is P17 privacy, security, accessibility and load review.

## Phase 15 evidence

[Subscriptions guide](docs/SUBSCRIPTIONS.md) · [API](docs/API.md)

- Added the platform package, Subscription page, navigation, CI workflow and integration tests. Updated employee creation and import, document capacity checks and analytics generation and delivery. V33 creates five tenant tables. Shared V34 adds isolation, restricted grants, an operator-only request registry, retry-safe provisioning and suspension controls. Startup checks 76 protected business tables.
- The sandbox is opt-in. An expired grace period pauses seat additions and new analytics while preserving existing HR data. Named internal support grants allow aggregate usage reads only, with audit, expiry, resolution and revocation.
- H2 clean verification and PostgreSQL 19 each passed 54 active tests. All 22 restricted shared tests passed separately. Fixed tenant binding before checking seats. Verified grace, stale invoices, exact payment replay, company isolation, provisioning retries, suspended writes and session invalidation. Chrome verified concurrent duplicate events, trial, seat limits, renewals, feature controls, restricted usage, revocation and mobile layout. The demo exceeds Core capacity, so the UI now explains the restriction. A smaller database fixture exercised Core.
- TypeScript, formatting, two frontend tests and bundle passed. Verified backup copies of the previous demo database and JAR before upgrading V31 to V33. Readiness returned UP. Verified inactive trial, Billing, Support, Reports, desktop, mobile, directory and offline checks.
- Docker unavailable. The 47 container tests and hosted CI remain unverified. Fixed example prices and document version quotas are evaluation choices. No gateway, real money, public onboarding, full operator dashboard, external support impersonation, custom domains, global messaging, complete data export or closure. See the guide for remaining production work.

## Phase 14 evidence

[Analytics guide](docs/ANALYTICS.md) · [API](docs/API.md)

- Added the analytics package, React Reports integration, charts, filters, saved snapshots, CSV, XLSX, print preview and daily in-app delivery. V31 adds two tables. Shared V32 adds forced tenant policies, scoped references and grants. Startup checks 71 protected tables.
- HR and administrators can view their own generated analytics. Only administrators can view payroll totals, export analytics or enable daily delivery. The server rechecks current permissions, owner, company, expiry and payroll visibility. Existing operational downloads and legacy payroll permissions remain separate.
- Clean H2 and standalone PostgreSQL 19 each passed 52 active tests. All 21 restricted shared tests passed separately. Covered snapshot stability, dated headcount, repeated roster revisions, 50% attendance, overtime, formula-safe CSV, expiry, concurrent daily delivery, foreign-owner denial, role loss and cross-company denial.
- Formatting, TypeScript, two frontend tests and bundle passed. Chrome matched 20 report rows across the screen, CSV, XLSX worksheet and print preview, generated a PDF, checked history and scheduling and verified HR mobile restrictions. Verified backup copies of the prior JAR and database before upgrading the demo from V29 to V31. Readiness, report navigation, desktop, mobile, directory and offline checks passed.
- Docker unavailable. The 45 container tests, hosted CI, independent privacy review, large-tenant performance and native spreadsheet compatibility remain unverified. Current assignments limit historical accuracy. Payroll totals use simulated INR payslips. Office filters exclude hiring. No external delivery.

## Phase 13 evidence

[Offboarding, benefits and workforce planning](docs/LIFECYCLE.md) · [API](docs/API.md)

- Added the lifecycle package, application and identity checks, React Lifecycle screens, navigation, browser test and CI workflow. V29 adds departures, plans, elections, position forecasts and succession records. Shared V30 adds scoped references, permissions and forced tenant isolation. Startup checks 69 tables.
- Administrator scheduling sets the cutoff at company midnight following the last working day. Clearance is separate. Archival checks asset custody and reporting lines. Late administrator handover requires an expired cutoff. Succession nominations are private to their administrator author. Benefits store dependent counts only.
- PostgreSQL 19 passed 49 standalone and 20 restricted shared tests. Cases include concurrent enrollment, ineligibility, closed windows, role and company boundaries, private nominations, cutoff before archive, asset holds and late handover. Chrome initially caught an employee ID comparison hiding handover fields. The comparison was corrected.
- H2 clean verification passed 49 active tests. Formatting, TypeScript, two frontend tests and production bundle passed. Chrome passed enrollment, nomination, resignation, approval, handover, interview, clearance and mobile checks after the fix. Verified backup copies of the database and JAR before upgrading V27 to V29. Readiness, all three pages, Helpdesk, desktop, mobile, directory and offline checks passed.
- Docker unavailable. The 42 container cases, hosted CI, independent security assessment, live payroll, statutory settlement, insurance providers, document signing and external account revocation remain unverified. No actual insurer enrollment, deductions or payouts. Letter drafts and budget forecasts require review. See the guide for coverage and archival limitations.

## Phase 12 evidence

[Portals and privacy](docs/PORTALS.md) · [API](docs/API.md)

- Added the portal Java package, React Portal page, navigation, styles, tests and CI browser workflow. V27 adds five case and community tables. Shared V28 adds scoped foreign keys, forced row policies and grants. Startup checks 64 protected tables.
- My workspace links existing self-service workflows. My team rechecks same-department direct reports. Helpdesk restricts cases to the reporter and selected HR officer. Internal notes stay with that officer. Anonymous grievances are disabled. Community stores participation separately from totals and withholds results until closure with five responses.
- Chrome verified four roles, direct report removal, keyboard and mobile navigation, grievance privacy, internal notes, resolution, rating, announcement, recognition, voting and suppressed results. TypeScript, formatting, two frontend tests and production build passed.
- Corrected transactional service access after the initial PostgreSQL run. The new concurrency fixture now retires its temporary HR reviewer to preserve the existing delegation test.
- H2 clean verification and standalone PostgreSQL 19 each passed 45 active tests. All 19 restricted shared tests passed separately. The 38 container cases were skipped. Verified concurrent voting and resolution, disclosure at five, suppression at four, role and assignment loss, publication rules and cross-company denial. Verified a backup of the V25 database and preserved Phase 11 release JAR because the build target lacked the old JAR. Upgraded the local demo to V27. Readiness, workspace, Helpdesk, Community, Expenses, desktop, mobile, directory and offline checks passed.
- Docker unavailable. Hosted CI, live provider checks, independent privacy and accessibility reviews remain outstanding. Existing departmental workflows retain their permissions. See the guide for deferred tax, exit, interview, rewards, reminders, case continuity and reporting work.

## Phase 11 evidence

[Operations guide](docs/OPERATIONS.md) · [API](docs/API.md)

- Added the operations Java package, payroll preview link, React Operations page, navigation, browser checks and CI step. V23 and V24 add ten business tables, forced tenant policies, scoped references and restricted grants. V25 and V26 link payments to simulated adjustments. Shared startup now checks 59 protected tables.
- Clean Java verification with H2 and standalone PostgreSQL 19 each passed 39 active tests. Covered claim limits, receipt denial, partial approvals and payments, retry-safe preview adjustments, unauthorized writes, correction, daily limits, locked entries, concurrent assignment, acknowledgement, transfer, stale updates and return.
- TypeScript, formatting, two frontend tests and production bundle passed. Chrome checked a manager, administrator and mobile employee through partial reimbursement with a payroll preview, summary, project setup, time approval, declared costs, custody, acknowledgement, damage, maintenance and release. Desktop, mobile, directory and offline checks passed. A first run exposed an ambiguous Reports selector. A later H2 run caught incompatible migration syntax. Both were fixed and rerun.
- All 18 restricted shared PostgreSQL tests passed separately on a fresh database, including cross-company reads, denied asset mutation and reuse of tenant-local names and tags. Verified backup copies of the prior demo database and JAR before upgrading from V21 to V25. Readiness returned UP. Expenses, Project time, Assets, Learning and desktop, mobile, directory and offline smoke checks passed on port 8080.
- Synthetic evaluation only. Manager or HR first review and administrator finance review require production access review. No payment transmission, automatic project payroll or billing, exit clearance, live receipt scanning, hosted CI or Docker evidence. The 32 container tests remain unexecuted. See the guide for limits on reporting, corrections and generic workflow integration.

## Phase 10 evidence

[Performance and learning guide](docs/DEVELOPMENT.md) · [API](docs/API.md)

- Added the development feature package, Development.tsx, browser workflow and CI step. V21 adds six tables for cycles, assignments, goals, feedback, versioned courses and enrollments. V22 adds forced row security, scoped references and restricted column grants. Shared startup checks 49 protected tables.
- Clean H2 packaging and standalone PostgreSQL 19 each passed 36 active tests. All 17 restricted shared tests passed separately. Cases include reviewer visibility, rating bounds, expired cycles, independent publication, weighted scoring, cross-company denial, immutable course versions, publication retries, concurrent completion and single notification delivery.
- TypeScript, formatting, two frontend tests and production bundle passed. Chrome verified the employee, manager and administrator appraisal journey, feedback privacy, mobile training, incorrect then successful answers, certificate display and learner feedback. Verified demo database and JAR backups before migrating to V21. Readiness, Performance, Learning, Payroll, desktop and mobile checks passed.
- Docker unavailable. The 29 container cases and hosted CI remain unverified. No live scanner, video provider, third-party credential verification, production release or salary changes. Single peer, one-question assessment, manual cycle dates and skill coverage limitations are documented in the guide.

## Phase 9 evidence

[Payroll guide and release blockers](docs/PAYROLL.md) · [API](docs/API.md) · [Compliance review](docs/COMPLIANCE.md)

- Added PayrollApi, PayOffice, PayrollMath, RuleEvidence and Payroll.tsx, payroll tests, browser checks and a CI step. V19 introduces salary terms, adjustments, proposed rule evidence, independent input checks and immutable monthly simulations. Shared V20 adds forced tenant isolation and append-only runtime access. Startup checks 43 protected tables.
- Clean H2 packaging and standalone PostgreSQL 19 each passed 33 active tests. Cases include rounding, proration, loss of pay, adjustments, rule replay and coverage, stale previews, two racing locks and immutability after revision. All 16 restricted shared tests passed including cross-company denial and blocked salary edits. The later coverage endpoint was exercised in H2 and standalone PostgreSQL only.
- Frontend lint, two component tests and production build passed. Chrome exercised salary setup, an adjustment, calculation, lock, history and mobile layout on an isolated demo. Verified byte-for-byte backups before migration of the local demo to V19. Readiness, payroll navigation, disabled live state, leave balances, directory and mobile checks passed on port 8080.
- No qualified review, approved statutory examples, production processing, bank export, settlement or deployment. The evidence register supports percentage examples only. Proposed statutory percentages never affect payroll. Input checks do not approve payroll runs. Docker unavailable, leaving 26 container cases and hosted CI unverified.

## Phase 8 evidence

[Leave rules and limitations](docs/LEAVE.md) · [API](docs/API.md)

- Added LeaveService, Leave.tsx, the scoped workspace projection, controller, test cases, CI workflow and browser script. V17 stores policy versions and signed ledger movements. Shared V18 adds forced isolation and tenant references. Startup now checks 38 protected tables.
- Clean Maven packaging passed. After adding two more regression cases the final H2 and standalone PostgreSQL 19 runs each passed 30 active tests. All 15 shared tests passed separately with restricted PostgreSQL including tenant switching and foreign cancellation denial. The approval race produced one success and one conflict with a single deduction. Coverage also includes retained policy versions, credits, probation, monthly accrual, holidays, carry limits, legacy opening reserves, delegation and cancellations.
- Frontend lint, two component tests and production bundle passed. Chrome verified a new policy, an employee half-day request on mobile, independent approval, cancellation and ledger entries on an isolated demo. The local demo database and prior JAR were backed up and compared byte for byte before migration to V17. Readiness, existing leave history, balances and tabs passed on port 8080.
- Docker unavailable. The 24 Testcontainers cases and hosted CI remain unverified. No external provider or payroll action. Eight-hour days, calendar-year balances, carry rules and approval scope need employer review. Parental eligibility, unpaid pay effects and encashment remain unresolved.

## Phase 7 evidence

[Attendance rules and outstanding scope](docs/TIME.md) · [API](docs/API.md)

- Added Schedule, Timekeeping and TimeApi, the React Attendance page, Chrome workflow, Java tests and CI step. V15 preserves daily records and adds schedules, sessions, calendar entries, corrections and cutoff history. V16 adds shared isolation and reviewer permissions. Startup checks 36 tables.
- Clean packaging and standalone PostgreSQL 19 passed 25 active tests each. Coverage includes concurrent punches, breaks, overlapping rosters, holiday exclusion, DST, independent approvals and cutoff enforcement. All 14 restricted shared tests passed on rerun including cross-company session visibility. The first shared browser launch failed before activation.
- TypeScript, formatting, two component tests and production bundling passed. Chrome verified offline rejection, remote time, breaks, mobile layouts, calendar publication and CSV download on a disposable demo. The existing demo was backed up and migrated to V15. Readiness and attendance navigation passed.
- No production deployment. Docker-only tests and hosted CI remain unverified. Network policy, devices, statutory or employer rules, privacy-sensitive features and external calendar providers remain unverified. No payroll effect. Further scheduling and correction limits are recorded in the guide.

## Phase 6 evidence

[Document and onboarding operations](docs/JOINING.md) · [API](docs/API.md)

- Added document and onboarding packages, the AWS Java SDK storage adapter, loopback scanner client, portal acknowledgement and evidence, joining tasks, milestone notices, conversion checks and two React screens. V13 creates five tables and V14 applies shared constraints, grants and forced row policies.
- Clean packaging passed. H2 and standalone PostgreSQL 19 each passed 18 integration, two scanner and two architecture tests. All 13 shared tests passed separately with restricted PostgreSQL. Concurrent conversions produced one employee and membership. The candidate code stopped working and a second company could not download the evidence. The scanner protocol fixture exercises clean, blocked, error and disconnected outcomes. Shared tests simulate scanner verdicts.
- Frontend lint, two component tests and the bundle passed. Chrome verified approval, workforce, recruitment and document workflows. The combined run timed out at onboarding login after the preceding tests. The onboarding check passed in an independent disposable demo, now a separate CI step. The retained demo was backed up and migrated from V11 to V13.
- No production changes, live file transfers, live scans or signature requests. Docker unavailable, leaving 18 Testcontainers cases and hosted automation unverified. Permanent disposal, plan reassignment, production storage, scanner validation and electronic signatures remain open.

## Phase 5 evidence

[Hiring guide and limitations](docs/RECRUITMENT.md) · [API](docs/API.md)

- Added a scoped hiring service, assessment service, candidate portal, recruiter hiring file, internal roles, sourcing, hiring analytics and Chrome workflow. V9 and V11 add recruitment and agency records. Shared migrations V10 and V12 enforce tenant references and row policies.
- A clean Java package passed. The latest 17 integration and two architecture tests passed on H2 and again with standalone PostgreSQL 19. Duplicate simultaneous submissions produced one success, one conflict and one submission event. Other cases include late submission, manual grading, scorecard requirements, agency archives and separate offer reviewers. All 12 shared tests passed separately, including applicant isolation and grading with the restricted database login.
- Frontend lint, two component tests and production bundle passed. Chrome ran approval, workforce and two-browser hiring workflows against an isolated demo. Hiring coverage includes text résumé import, consent and withdrawal, private portal return, messages, timed testing and mixed evaluation. The retained demo was backed up, migrated from V7 to V11 and passed readiness, responsive navigation and careers checks.
- Docker unavailable. The 17 Testcontainers cases and hosted CI remain unverified. No external mail, identity checks, provider integrations or production deployment occurred. Use only synthetic data pending the controls in the hiring guide.

## Phase 4 evidence

[Approval guide and operations](docs/APPROVALS.md) · [API](docs/API.md)

- Added the Java workflow package, profile decision notices, React approval and notification screens, migrations V7 and V8 and a browser check in CI. Shared mode checks forced row policies on 20 tables.
- A clean package passed 14 integration and two architecture tests. The standalone PostgreSQL 19 run also passed 14 integration and two architecture tests. The 11 shared tests ran separately and passed using restricted PostgreSQL, a single connection pool, intercepted mail and Chrome. Tested competing actions, delegation expiry, threshold routing, cancellation, replay, scheduled visibility, recipient isolation and uncertain delivery.
- Lint, two frontend tests and the web bundle passed. Chrome verified mobile submission, desktop approval, read status, history and existing workforce workflows on a separate demo. The retained demo was backed up and migrated from V5 to V7. Readiness, responsive checks, directory and approval navigation passed.
- Docker unavailable. The 14 container tests, hosted CI and live providers remain unverified. No external email or production deployment. Generic requests do not execute other modules' business transactions. See the guide for routing, polling and delivery limitations.

## Phase 3 evidence

[Workforce guide and limitations](docs/WORKFORCE.md) · [API](docs/API.md)

- Added organization configuration, reporting hierarchy, employee assignments and history, personal update reviews, personnel records and atomic CSV import. V5 adds workforce storage. V6 scopes shared references, access grants and row policies.
- A clean Java package passed 11 H2 and two architecture tests. The nine shared tests ran separately and passed with restricted PostgreSQL 19, intercepted mail and Chrome. Docker was unavailable, so 11 container tests remain unverified.
- Frontend lint, two tests and production build passed. Chrome exercised workforce changes against a disposable demo. After a local backup, the existing demo migrated from V2 to V5 and passed readiness, directory and responsive browser checks.
- No production deployment. Calendar integration, secure files, broader acceptance testing and hosted CI remain outstanding.

## Phase 2 evidence

[Shared setup and limitations](docs/SHARED.md) · [API](docs/API.md)

- Added opt-in shared mode, membership-based switching, scoped role permissions, email verification, account recovery, encrypted authenticator enrollment, revocable sessions, JWT access and rotating refresh cookies. Shared mode uses Flyway V3 and V4. Populated legacy databases are excluded.
- Eight tests passed in SharedTest using PostgreSQL 19, a restricted login, a single-connection pool, intercepted mail and a real Chrome browser. Coverage includes direct foreign-key and row-policy rejection, lower-privilege switching, rollback, public careers, revoked grants, repeated codes, session replay, account lockout, recovery, employee activation and deactivation.
- The default build passed nine pilot and architecture tests. It skips the eight separately executed shared tests and seven Docker-only tests. Two frontend tests, lint, web bundle, demo readiness and the desktop/tablet/mobile browser checks passed.
- No external mail sent. The temporary database was stopped. No production changes. Provider verification, Docker, hosted CI, platform support controls, import of existing customers, and isolation of future storage, cache and worker paths remain outstanding. No SaaS module is marked production complete.

## Phase 1 evidence

- The wrapper verifies Maven 3.9.11 with SHA-256. The frontend pins direct versions with a lockfile. A clean copy of the staged files installed, compiled, migrated a new demo database, started and passed browser checks.
- Nine Java tests passed on H2 and nine on standalone PostgreSQL 19. The additional seven Testcontainers cases use Docker and were skipped locally. Redis interruption returned readiness 503 while liveness remained UP. Configuration tests rejected missing credentials and mixed profiles.
- Two frontend tests, TypeScript checks, Prettier and the production bundle passed. npm audit reported zero known vulnerabilities for the tested lockfile. Chrome verified 1440, 768 and 390 pixel widths, theme switching, directory search and the public offline fallback.
- Docker CLI was unavailable. Compose and CI YAML parsed locally. Docker image, Compose execution, containerized PostgreSQL 17, hosted workflow and Trivy have no verified result. No staging or production deployment occurred.
- The new employee page API and probes are described in [API](docs/API.md). No Flyway migration or business page was added. Existing role scope, single-company sessions and simulated payroll remain. Full accessibility and tenant isolation have not been established.

## Phase 0 history

The baseline commit 1decd92 preserves the single-company pilot. Phase 0 adds documentation and local Git history. No migration, endpoint, page, dependency, deployed service or runtime security control changed. No paid service was connected.

- [Requirements](docs/PRD.md) and [register](FEATURE_MATRIX.md) cover 32 modules, 542 feature bullets, 13 roles, 20 business scenarios and 16 release targets.
- [Architecture](docs/ARCHITECTURE.md), [boundaries](docs/MODULES.md), [database](docs/DATABASE.md), [API](docs/API.md), [threats](docs/SECURITY.md) and [permissions](docs/PERMISSIONS.md) describe the proposed migration.
- [Testing](docs/TESTING.md), [deployment](docs/DEPLOYMENT.md), [recovery](docs/BACKUP_RECOVERY.md) and [compliance](docs/COMPLIANCE.md) specify evidence required before release.
- [Master prompt](docs/MASTER_PROMPT.md), [repository rules](AGENTS.md), [review guide](docs/INTERVIEW_GUIDE.md) and [19-phase plan](IMPLEMENTATION_PLAN.md) guide subsequent work.

The central risk is exposing legacy queries to a shared database. Keep tenants isolated until the P02 tests pass. External integrations require provider approval and credentials. Confirm data migration, identity assurance, residency, retention, payroll sign-off and load targets before their respective milestones.

## Phase 0 checks

Verified source order and exact wording for all 542 bullets, 13 role contracts, 20 failure scenarios and 16 release criteria. With 20 engineering groups, the register has 611 unique IDs and 611 distinct proposed test references. Verified phase order, module graph acyclicity, local links, Markdown fences and ZIP contents. These are documentation checks. No application builds or business tests were rerun for this documentation-only change.
