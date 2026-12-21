# Architecture review · Phase 0

> Phase 2 adds an opt-in [shared profile](SHARED.md). Its runbook distinguishes the implemented boundaries from the pilot and target design below.

## Baseline at 1decd92

| Surface | Evidence | Consequence for migration |
|---|---|---|
| Runtime | Java 21, Spring Boot 3.5.14, MVC, Security, validation, JDBC, Flyway, PostgreSQL driver and H2 in pom.xml | Keep working endpoints behind contract tests. Introduce JPA per feature with schema validation. |
| Identity | PeopleCore.java uses form login, BCrypt cost 12, CSRF, in-process sessions and IP counters. Workspace.Access resolves one employee role. | Identity and employment need separate lifetimes. IP counters do not coordinate replicas. |
| Read path | Workspace.workspace returns maps from multiple tables including leave reasons, pay and audit rows depending on role. | Split into authorized projections with independent scopes and pagination before shared service. |
| Writes | TimeOffice, Recruitment, Workspace and Compensation mix transport, transaction rules and SQL. | Extract services one operation at a time. Retain locking and rollback tests. |
| Browser | React 19, TypeScript 5, Vite 7, Lucide, Inter and CSS in web. One main component owns navigation, queries, forms and tables. | Keep the working pilot. Introduce route-based layouts and API contracts incrementally. |
| Operations | Two Flyway migrations, packaged UI in one Java image, GitHub workflow with PostgreSQL service and Docker build | No verified shared tenancy, staging, Redis, telemetry, backup drill or commercial payroll. |

## Target request and event paths

```mermaid
flowchart LR
  Browser --> Edge[TLS and rate limits] --> App[Spring Security]
  App --> Membership[Identity and active membership]
  Membership --> Policy[Entitlement, permission and resource scope]
  Policy --> Service[Module application service]
  Service --> DB[(PostgreSQL with RLS)]
  Service --> Cache[(Scoped Redis)]
  DB --> Worker[Outbox worker]
  Worker --> Providers[Email and signed integrations]
  Worker --> Storage[Private files and quarantine]
```

One Java deployable serves the same-origin React client. Separate workers can run from the same build. Isolate assessment execution in a separately restricted runner if ever enabled. A worker re-establishes tenant scope from its durable job, checks current permissions for exports and signs no public object URL by default.

Packages follow com.peoplecore.<module> with api, application, domain and infrastructure subpackages. Only published commands, queries and events cross module boundaries. Keep persistence types private. Add architecture tests against circular imports and direct foreign repository calls. [Module graph](MODULES.md) gives ownership and dependencies.

**Example conversion.** Onboarding asks recruiting to lock an accepted application, asks people to create an employee using a unique source reference, then links it and records the event in one transaction. Identity provisions an invitation after commit. Failed delivery retries the invitation only. A concurrent retry returns the existing result. A missing document blocks conversion before a write.

## Dependency decisions

Use the [candidate stack](STACK.md) as a selection list. No runtime packages change in Phase 0. In P01 verify support and pin a compatible Java 21 Boot BOM, Maven Wrapper checksum, Node toolchain and lockfile. Keep Flyway as schema owner. Add Spring Data JPA/Hibernate for aggregates, MapStruct for DTO mapping, Springdoc for HTTP contracts, Testcontainers for actual PostgreSQL behavior, Actuator and Micrometer for probes and measurements. Retain parameterized JDBC for explicit reporting projections under the same transaction rules.

Use TanStack Query for remote data, Table for server queries, React Hook Form and Zod for input, Tailwind and shadcn/ui for accessible primitives, Recharts for summaries and Redux Toolkit only for shared client preferences. Switch from pilot teal to the PRD navy palette in the foundation phase. Partition query keys by membership and clear all caches on switch. PWA caching initially covers versioned static assets only. Internationalization uses locale keys, ISO currencies and tenant zones. Never queue private offline changes without a separate review.

Redis handles temporary state and shared limits. Database outbox polling precedes any broker. Introduce Quartz for clustered calendars or Batch for resumable bulk work only after proving need. PDFBox, POI, calendar widgets and external adapters enter with their consuming features. See [tenancy](adr/001-tenancy.md), [delivery](adr/002-delivery.md) and [authentication](adr/003-identity.md).

## Phase 1 implementation

Feature code now sits in identity, people, time, recruiting and payroll packages. Foundation owns the environment guard and shared error mapping. ArchUnit checks direct package cycles and prohibits references into foreign repository, infrastructure and internal packages. The new directory query uses a separate service and narrow records. Existing SQL controllers still need incremental extraction. Spring Data JPA, Hibernate validation and MapStruct processing are available. Flyway still owns the schema. No entity rewrite or migration was performed.

The shell adds a light and dark palette, keyboard focus handling, local regional preferences, a manifest and an offline fallback limited to public assets. Financial amounts remain INR. The user-selected zone affects interview and audit table display only. Attendance rules, interview entry and the dashboard use India Standard Time. Application code is still single-company. Future tooling in STACK.md and the P00 design remains proposed unless explicitly listed as delivered.
