# Database design and migration

> Phase 2 adds an opt-in [shared profile](SHARED.md). Its runbook distinguishes the implemented boundaries from the pilot and target design below.

V1 contains departments keyed by name, globally unique employee email, attendance keyed by employee and day, leaves, jobs, applications, payroll, reviews and audit. V2 links a unique employee to an application. Neither migration provides tenant scope. Preserve both checksums. The [domain catalog](DATA_CATALOG.md) lists proposed relations.

| Proposed relationship | Invariant |
|---|---|
| users → memberships ← tenants | Unique tenant and user pair. An identity has no implied workspace rights. |
| memberships → role grants → permissions | Tenant role grants cannot reference another tenant’s role. Scope and expiry are checked on use. |
| departments → employees → effective assignments | Unique tenant and employee code. No overlapping primary assignments. Preserve prior manager and site. |
| jobs → applications → onboarding → employees | Unique tenant, vacancy and candidate. One employee per converted source. |
| employees → shifts, punches and leave ledger | One open punch per employee via partial unique index. One posting per source decision. |
| periods → payroll runs → immutable lines → adjustments | Unique final run per tenant, legal entity and period. Preserve input hashes, policy versions and currency. |
| workflow versions → instances → tasks → actions | Lock the decision or compare versions. Pin workflow rules at submission. |
| outbox → delivery attempts | Unique consumer receipt per tenant and event. Persist retry state separately from business records. |

Use UUIDs for new public identifiers. Include tenant_id in non-null composite references such as applications(tenant_id, job_id) to jobs(tenant_id, id). Index tenant first, then status, business date and stable ID for searches. Store instants in timestamptz, business dates separately and IANA zone on effective policy. Keep money decimal with explicit currency, rounding mode and scale. Test query plans and page bounds at representative volumes.

## Tenant transaction contract

1. Authenticate and resolve an active membership through a narrow lookup restricted to the principal. A route slug only selects a candidate workspace.
2. Start a transaction before any tenant query. Set the verified tenant using transaction-local set_config with bound parameters on that same connection. Missing context must deny reads and writes.
3. Enforce both USING and WITH CHECK restrictions, enable and force RLS on all owned relations. Use a runtime role without ownership, superuser or BYPASSRLS privileges. Separate migration credentials. Disallow ambient session settings and unscoped repository execution.
4. Commit or roll back before returning the connection. Repeat setup for new transactions, async jobs and retries. Test pool reuse with a single connection including failed requests. The application remains responsible for user-level authorization.

## Staged import

Rehearse on a restored synthetic copy. Inventory each source and explicitly approve its sole company mapping. Add new tables and nullable mapping columns with forward Flyway migrations. Backfill per source in restartable batches, preserving legacy IDs in a mapping table. Review conflicting identities manually. Do not merge by email alone. Interpret historical local timestamps only after confirming source zone. Mark pilot payroll as simulation. Quarantine unmapped rows.

Reconcile per-company counts, orphan references, historic approvals and decimal totals. Freeze writes for the final delta. Validate composite constraints, non-null keys and RLS before traffic. Retire the legacy read path for shared tenants. Roll back to the isolated application only before shared writes. After cutover stop writes, reconcile deltas and use a forward repair or reviewed restore. No destructive migration in this phase.
