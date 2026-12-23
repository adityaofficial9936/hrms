# Phase 17 verification · 23 December 2026

**Release blocked.** This is an internal engineering review using synthetic fixtures. Independent security, privacy and accessibility sign-off is outstanding. The Java backend and schema are unchanged from fea0f5d. No new API, migration, employee data collection, export permission or retention decision was introduced.

## Security and privacy

|Control|Local evidence|Open work|
|---|---|---|
|Tenant access|SharedTest exercises scoped references, role changes, suspended membership, cross-company resource access, session replay and a one-connection pool. All 23 shared tests passed on native PostgreSQL.|Review coverage of denied-event audit and worker failure, including pool timeout recovery.|
|Sensitive data|PeopleCoreTest covers casePrivacy, disclosureThreshold, restrictedPlanning, analyticsScope, privateDocuments and subscriptionLifecycle. The read test checks no-store on both endpoints and excludes email from directory results.|Establish employee and payroll access logs, independent audit review and retention policy. Verify encryption, key rotation and log redaction in staging.|
|Browser storage|The service worker allowlists the icon and offline page. The browser check rejects API entries in Cache Storage. Preferences use local storage and the sign-out flag uses session storage.|Review browser history, downloaded files and shared-device behavior manually.|
|Supply chain|npm audit initially reported two high findings for parse5 and the dependent jsdom. Updated test-only jsdom to 29.1.1, pinned axe-core 4.14.1 and repeated the audit with zero reported findings.|Docker and Trivy unavailable. Java dependency, image and secret scan evidence remains outstanding.|
|Files and incidents|FileInspectionTest exercises a simulated scanner and container validation. The onboarding browser test checks quarantine.|Verify live antivirus, incident escalation, response exercises and protected backups before using real data.|

The approved visibility rules remain in force. Confidential cases stay with the reporter and selected HR officer. Anonymous grievances remain disabled. Survey totals require closure and five responses. Support requires an expiring administrator grant for usage totals. Status keys remain limited to integration health. No external AI is enabled. Privacy request handling, consent, erasure, retention schedules and legal holds await owner decisions. Do not treat a helpdesk ticket as authority to export or delete data.

## Quality gates

Use Java 21, Node 22 and Chrome. Build the frontend before packaging. Run the [database suites](TESTING.md) against new test databases only. Clean H2 verification and standalone PostgreSQL each ran 56 active tests successfully. Each reported 71 skips comprising 48 Testcontainers cases and 23 shared cases. The shared suite ran separately. Do not sum these runs as distinct tests. Frontend lint, two Vitest cases, the bundle and Java formatting passed.

Use a fresh temporary working directory with the demo profile bound to 127.0.0.1 on port 18099. Keep outbound delivery disabled. Run the following from web as shown in the verification workflow.

```sh
node quality-check.mjs
node load-check.mjs
```

The keyboard test exercises the skip control, page focus, mobile menu focus and Escape return. The axe scan uses WCAG A and AA rule tags across nine states including the dashboard, employee directory, reports, integrations, drafts, dark tablet and phone layouts. The initial visible-label mismatch for the leave count was corrected. Automated results cannot certify WCAG compliance. Manual screen reader testing, high zoom, forced colors and the remaining role-specific forms still need review.

The load check uses four independent authenticated browser contexts for the same synthetic administrator, three warmup reads per client and 30 measured reads per client per route. It measures elapsed client time through JSON parsing and field checks, applies nearest-rank p95 and requires zero errors and p95 under 300 ms. The first local H2 run measured 6 ms for GET /api/v1/employees?limit=10 and 70 ms for GET /api/v1/workspace with zero errors in 240 measured reads. This short smoke test does not establish production capacity. Agree tenant sizes and write mix, then run sustained k6 tests on shared PostgreSQL with pool and query metrics. k6 was unavailable locally.

The packaged build passed the 15 existing standalone Chrome workflows and the new keyboard, Cache Storage and accessibility checks. The nine axe scans returned zero violations. The repeat load run measured 5 ms directory p95 over 120 reads in 126 ms and 36 ms workspace p95 over 120 reads in 744 ms, with no errors. These durations exclude warmup.

## Business cases

|Cases|Evidence and remaining limits|
|---|---|
|B01, B03, B04|attendance and punchRace reject duplicate check-in. approvalRace rejects conflicting leave. ScheduleTest checks night shifts across both daylight saving transitions.|
|B02, B05, B06|approvalRace, hire and payrollPeriodRace cover competing actions. Full manager balance verification, injected mid-conversion failure and live payroll finalization remain open.|
|B09, B10, B12, B19|privateProfile, shared isolation tests, exitCutoff and subscriptionLifecycle cover record visibility, account cutoff and paid-feature restrictions. Audit completeness awaits review.|
|B15, B18|Scanner fixtures, quarantine, reportDelivery and signed receipt tests cover selected failures. Live scanner and process termination exercises remain open.|
|B07, B08, B11, B13, B14, B16, B17|No new acceptance claim for finalized payroll changes, provider failure, live payments, delegation, policy history, database interruption or Redis failure.|
|B20|The first test used an invalid H2 location and the environment guard refused startup. Retested using two isolated working directories with separate verified copies of the pre-Phase 16 demo database at data/demo.mv.db. The Phase 17 build migrated one copy to V35. The archived Phase 15 JAR started with the other copy. Both returned readiness UP and passed desktop, mobile and directory checks. No original backup was modified. This is a local matched-pair restore drill. PostgreSQL point-in-time recovery, object consistency, RPO and RTO remain untested.|
