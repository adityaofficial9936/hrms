# PeopleCore delivery status · 21 December 2026

**Phase 1 implemented and locally verified. Container and hosted CI verification remain pending. P02 has not started.**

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
