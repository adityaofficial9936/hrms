# Threat model and verification plan

> Phase 2 adds an opt-in [shared profile](SHARED.md). Its runbook distinguishes the implemented boundaries from the pilot and target design below.

Assets include credentials, membership grants, employee identifiers, bank and salary details, applicant files, decisions, signing material and recovery copies. Trust boundaries are the browser and edge, application and database, worker and queue, private storage and scanner, platform support and tenant, and each external provider. Assume anonymous applicants, malicious insiders, compromised accounts, replayed messages and accidental operator mistakes.

|Priority and threat|Required mitigation|Evidence before enablement|
|---|---|---|
|Critical · cross-company access|Membership resolution, tenant-aware joins, forced row policies and scoped object keys|Exercise read, change, counts, export and download using another tenant’s valid IDs. Test rollback then pooled reuse.|
|Critical · privilege escalation|Deny by default, field allowlists, self-approval prohibition, separate support grants|Try role injection, expired delegation and deactivated membership during a session. No changes persist.|
|Critical · stolen credentials|MFA, rotation, session revocation, short token lifetime, device history, rate limits and recovery audit|Revocation and replay tests invalidate the affected session family. Recovery reveals no account existence.|
|Critical · payroll tampering|Separate preparer and approver, immutable snapshots and adjustment records|Concurrent finalizations produce one result. Attempts to rewrite finalized lines fail.|
|Critical · hostile uploads or code|Quarantine, private paths, size and content validation, scanner approval and isolated runner|Unavailable scanner blocks release. Runner has no application credentials or internal network access.|
|High · browser or cache disclosure|Strict origins, CSRF on cookie endpoints, CSP, secure cookies and no private service-worker responses|Cross-origin writes fail. Switching companies and using browser history cannot restore previous records.|
|High · webhook forgery or retries|Verify signatures and time window before parsing, store unique provider events and reconcile ambiguity|Invalid notifications change nothing. Duplicate events acknowledge without repeating effects.|
|High · logs and exports|Redact payloads, restrict exports, expire grants, audit access and neutralize spreadsheet formulas|Inspect log fixtures and exported files for secret or salary leakage. Revoke access mid-export.|
|High · abusive platform access|Time-limited approved purpose, independent audit, restricted read scopes and alerts|Expired support grant fails across UI and API. Review immutable access history.|
|High · outage and supply chain|Bounded retries, health checks, tested recovery, pinned dependencies and scans|Run database and Redis failure drills, dependency, secret and image checks.|
|High · optional AI leakage|Tenant-filter retrieval, minimize inputs, explicit approval for providers and no autonomous decisions|Cross-company retrieval and employment mutations are denied.|

The pilot lacks the shared tenant boundary. Its demo uses public test credentials, its request counters live in memory, and the workspace aggregates sensitive fields. Keep it loopback-only with synthetic data. Design controls above are pending implementation. Review with security and privacy owners before real records enter any environment.
