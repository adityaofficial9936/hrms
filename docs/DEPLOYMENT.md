# Deployment design

The pilot has a multi-stage Dockerfile and a CI definition. Follow the root README for isolated execution. No staging or production environment has been verified.

|Environment|Data and controls|
|---|---|
|Demo|Loopback, synthetic file-backed H2 only|
|Development|Planned Compose PostgreSQL and Redis, local private object store and intercepted email|
|Test|Fresh disposable PostgreSQL with separate roles, deterministic fixtures and provider sandboxes|
|Staging|Production-like topology, synthetic or approved sanitized records and isolated credentials|
|Production|Approved region, managed encrypted data services, restricted network, secret rotation and monitored backups|

Current variables are DATABASE_URL, DATABASE_USER, DATABASE_PASSWORD, ADMIN_EMAIL and ADMIN_PASSWORD. The last two bootstrap the isolated pilot. Target configuration separates migration and runtime credentials, issuer and key references, origin allowlist, Redis, storage, scanning, mail, payments and telemetry. Bind secrets at runtime. Fail startup on missing required settings or demo settings outside the demo environment. Keep paid adapters disabled without explicit approval.

Build once from a reviewed commit. Gate on lint, formatting, frontend and Java tests, migration rehearsal, dependency and secret scans, image scanning and SBOM. Promote an immutable digest to staging. Run one controlled migration job, validate readiness, then canary the application. Liveness checks process health. Readiness checks mandatory dependencies. Restrict management endpoints. Observe HTTP latency, failed authorization, pool saturation, queue age, job retries and backup age through Micrometer, OpenTelemetry and Prometheus/Grafana. Omit PII and unbounded tenant labels.

For regression, stop rollout and pause consumers, route to the last compatible digest, verify read/write contracts and replay only reconciled events. If schema compatibility fails, keep writes blocked and follow [recovery](BACKUP_RECOVERY.md). Obtain authorization before infrastructure purchases, external deployment or production changes.
