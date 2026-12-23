# PeopleCore local release candidate · 23 December 2026

**Production decision — blocked.** No deployment, provider activation, traffic change or purchase was authorized. The package contains the previously tested Java and React binary from ac2a0be. Phase 18 adds local verification tools, evidence and operational guidance. It introduces no schema, API, grant or screen change. Use synthetic records only.

## Candidate handling

The local archive includes the runnable JAR, SHA256SUMS, the rehearsal and monitor output, and the operational review documents. Extract into a new directory and run `shasum -a 256 -c SHA256SUMS`. Compare the JAR against the independently recorded digest below. These hashes detect changes and do not authenticate the publisher. Keep the prior JAR and database recovery material separately protected.

- Candidate SHA-256 — `1bbad5823e1d2590f2127175b1622d9187164e38a4a70818091d79d7f03b8e1f`
- Previous SHA-256 — `456b60f5d219b6372456ddc558b4c2be5d1119c0c01a7e3c01b33a5cddd2878b`

For an isolated demo with Java 21, use an empty working directory and an absolute path to the extracted JAR. Keep port 8080 free. Do not set provider variables. The demo creates synthetic records, uses public credentials and signs in automatically.

```sh
java -jar /absolute/path/peoplecore-1.0.0.jar --spring.profiles.active=demo --server.address=127.0.0.1 --server.port=8080
```

## Evidence register

[Phase 17 results](QUALITY.md) apply to the unchanged JAR. Local measurements establish no production service level.

|Gate|Evidence and decision|
|---|---|
|Q01|Four synthetic sessions, 240 reads, no errors. Packaged p95 was 5 ms for directory and 36 ms for workspace. Sustained shared-database load remains open.|
|Q02|Three healthy local samples over roughly 20 seconds. No 99.9% availability claim. Define the measurement window and uptime source with operations.|
|Q03|Local authorization, privacy, revocation and retry tests passed. Independent security review outstanding.|
|Q04|23 shared PostgreSQL tests passed under restricted runtime credentials. More isolation and failure scenarios remain in the [test plan](TESTING.md).|
|Q05|15 standalone browser journeys passed. Unverified B cases remain listed in the quality review.|
|Q06|Critical-domain coverage percentage unmeasured. Instrument and assess the 80% target before sign-off.|
|Q07|npm audit returned zero after remediation. Java, image and secret scans, SBOM and signed provenance remain outstanding.|
|Q08|The drill automatically copied and checksum-verified a stopped synthetic H2 database. Scheduled encrypted PostgreSQL backups, object versions and age alerts remain unverified.|
|Q09|The marker survived recovery. Checkpoint age is an observation during a write freeze. The one-hour production recovery point target remains untested.|
|Q10|Recovery measurement begins after the candidate stops and includes alert detection, file restoration, prior application startup and browser verification. The four-hour production target requires a staging drill.|
|Q11|Nine automated accessibility states passed. Manual WCAG assessment remains open.|
|Q12|Simulation only. No independent payroll approval.|
|Q13|Retention, privacy requests, consent and jurisdictional decisions still require owner review.|
|Q14|Matched-pair local rollback passed. Rehearse live schema and traffic rollback under staging controls.|
|Q15|Both probes, request correlation and local outage detection tested. No on-call delivery, tracing backend, dashboards or managed alerts verified.|
|Q16|Loopback synthetic events only. Live provider contracts, credentials and delivery remain unverified.|

## Observed local recovery

The first run restored the prior application in 10.25 seconds. The final run recorded a 9.93-second checkpoint age and 9.07 seconds to verified recovery. No writes took place after the checkpoint. Both trials detected unavailability and recovered the seeded marker. Neither measures lost writes under concurrent production traffic.

## Reproduction

From the repository with Python 3.11+, Java 21, Chrome, Node 22 and installed web dependencies, use two trusted local JARs with independently reviewed digests. The rehearsal binds only to loopback port 18102. It creates disposable demo folders, seeds a random company name with the older binary, stops the process, takes a cold snapshot and starts the candidate against a verified copy. It checks the marker, stops the candidate, requires both probes to fail, then checks the prior JAR with a second copy of the snapshot. Temporary data and startup logs are discarded. Never supply untrusted binaries.

```sh
python3 -B -m unittest discover -s ops
python3 -B ops/rehearse.py --candidate "$CANDIDATE" --candidate-sha "$CANDIDATE_SHA" \
  --previous "$PREVIOUS" --previous-sha "$PREVIOUS_SHA"
python3 -B ops/monitor.py --samples 3
```

The separate monitor observes the running local demo on port 8080 every ten seconds. It emits JSON with time, latency, request ID and health only. Any failed observation returns a nonzero final exit code. Treat failed readiness as a reason to withhold traffic. On liveness failure investigate process health. If only readiness fails, inspect dependencies and connection pools before restarting. Keep request IDs in diagnostics and out of metric labels.

## Staged rollout checklist

1. Have engineering and security attach CI results, coverage, scan evidence, SBOM and an approved artifact digest. Obtain privacy, payroll and operations sign-off for applicable scopes. Confirm provider boundaries. Resolve or formally exclude every open gate before promotion.
2. Obtain explicit environment approval. In a separate staging environment verify TLS, trusted secrets, database roles and tenant isolation. The shared profile is separate from staging and prod. Do not combine profiles or assume that selecting staging provides shared tenancy.
3. Verify a recoverable database and matching object snapshot before migration. Rehearse restore, reconcile tenant counts, file hashes and workflow balances, and test alert delivery. Record observed write loss and recovery time.
4. Freeze incompatible writes and pause workers. Apply migrations once under controlled credentials. Verify readiness, a synthetic tenant journey, denied cross-tenant access, and job idempotency before an approved canary.
5. Halt on disclosure, duplicate side effects, failed probes or agreed service-level breaches. Preserve evidence and pause deliveries. Route back only when schema compatibility is established. Otherwise follow the [recovery runbook](BACKUP_RECOVERY.md) under explicit restoration approval. Reconcile pending work before resuming. Never automatically restore a stale snapshot over active records.
6. Require separate explicit production approval. No workflow in this phase promotes the artifact.
