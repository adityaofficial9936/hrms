# Recovery runbook proposal

Target RPO ≤1 hour and RTO ≤4 hours pending drills. Assign on-call incident lead, database owner, security contact and business verifier before launch. Schedule encrypted daily database snapshots, continuous WAL archival and object versioning with independent access controls. Keep key recovery material separate. Monitor backup age, failed archives and restore verification. Decide retention and replica region with privacy owners.

1. Declare incident, record detection and last trusted commit times, pause writes and deliveries, preserve audit evidence and identify affected tenants.
2. Select a trusted recovery point. Restore database and matching object versions into an isolated network with sending disabled. Validate keys, schema version, role grants and forced policies.
3. Reconcile tenant counts, foreign keys, leave postings, payroll totals, file hashes, outbox receipts and provider reconciliation IDs. Run cross-tenant denial checks and sample business journeys.
4. For one tenant, export reviewed scoped records from the isolated restoration and reconcile changes under approval. Never replace unrelated live tenant data to recover one company.
5. Obtain owner approval, switch traffic gradually and resume consumers after replay checks. Revoke compromised sessions and rotate affected credentials. Preserve investigation records.
6. Record lost-write interval and elapsed time to usable service. Compare with targets. Repeat after significant schema changes and on a scheduled drill cadence. Escalate missed targets before release.
