# Verification strategy

[Phase 17 local results, reproduction steps and release blockers](QUALITY.md)

> Phase 2 adds an opt-in [shared profile](SHARED.md). Its runbook distinguishes the implemented boundaries from the pilot and target design below.

The existing PeopleCoreTest methods session, restrict, attendance, approvalRace, pay and hire cover parts of authentication, role filtering, duplicate punches, overlapping requests and competing decisions, decimal arithmetic and candidate rollback. web/check.mjs covers dashboard navigation, a modal and mobile directory search. None proves SaaS isolation.

## Required suites

1. Every F row has a matching T identifier. Link it to test methods, commit, environment and result before marking verified. Compare real DTOs, persisted rows and event counts against explicit fixtures. B01–B20 are regression cases to add in the owning phases and repeat in P17. Q rows require measured release evidence.
2. Use JUnit and Mockito for domain invariants. Use PostgreSQL Testcontainers with Flyway, separate schema owner and restricted runtime accounts for transaction and policy tests. H2 is useful only for quick pilot checks. Test both fresh install and legacy upgrade.
3. Create companies A and B with identical employee codes, a dual member with different grants, an A-only user, a suspended member and a platform operator. Attempt foreign lookups, mutations, aggregate counts, batch import, reports, search, files, cache hits and worker dispatch. Assert no foreign result, side effect or recognizable metadata. Check sanitized denial audit. Switch A to B on pool size one after success, exception and timeout. Test absent context and direct composite reference violations.
4. Synchronize competing transactions before approval, conversion, finalization and delivery. Check exactly one durable effect, no balance drift and deterministic retry. Inject worker termination after remote acknowledgment. Reconcile before replay.
5. Use Vitest and Testing Library for component states, keyboard and role changes. Run Playwright for critical journeys on desktop, tablet and mobile, including interrupted forms and rejected API responses. Verify screen reader and contrast behavior manually.
6. Run k6 against agreed tenant sizes, concurrency and payloads. Collect p95 per route, errors, query counts and pool pressure. Report dataset, duration and warmup. Validate backup restoration, failover, image rollback and alerts in staging.

Phase 0 validation checks source coverage, unique requirement and test IDs, document links, graph consistency, packaging and Git whitespace. Application regression tests belong to implementation changes.

## Phase 1 commands

Run ./mvnw clean verify with Java 21 after building web. FoundationTest verifies package rules and unsafe configuration rejection. PeopleCoreTest also checks the probes, OpenAPI path, request IDs, authorization and page limits. With Docker, ./mvnw verify -Dpostgres.container=true additionally runs the seven inherited integration tests against PostgreSQL 17. Without Docker they are reported as skipped. For a disposable native PostgreSQL database set TEST_URL, TEST_USER and TEST_PASSWORD and run ./mvnw test. Never reuse an existing business database.

In web run npm ci, npm run lint, npm test and npm run build. With the demo running, node check.mjs exercises desktop, dark tablet and phone layouts, navigation, search, Escape and offline behavior. Set PEOPLECORE_URL for an alternate local demo port. Never point this check at a real tenant.
