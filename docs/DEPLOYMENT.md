# Deployment design

[Local candidate, monitoring and rollout gates](RELEASE.md)

> Phase 2 adds an opt-in [shared profile](SHARED.md). Its runbook distinguishes the implemented boundaries from the pilot and target design below.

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

## P01 local development

Docker Compose provisions the development dependencies only. The JVM runs on the host. Copy .env.example to .env and fill its four blank entries with a synthetic bootstrap email and separate generated passwords, using shell-safe quoting. Never commit .env. PostgreSQL keeps its initial credentials in the persistent volume. Changing the file alone does not rotate them.

After the frontend build, in a trusted local shell with Docker Compose and Java 21 installed, run the following commands from the root.

```sh
set -a
. ./.env
set +a
docker compose up -d --wait
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Use http://127.0.0.1:8080 and sign in with the bootstrap account. Stop Java before docker compose down. The development ports default to 5433 and 6380 on loopback. Keep the demo and dev processes on separate ports if running both.

Select exactly one of dev, staging, prod or demo. The unprofiled legacy pilot remains available with PostgreSQL and secure cookies. Staging and prod require DATABASE_URL with sslmode=verify-full, DATABASE_USER, DATABASE_PASSWORD, REDIS_HOST and REDIS_PASSWORD. Configure the trusted certificates for each endpoint and SPRING_DATA_REDIS_PORT when needed. Redis TLS and secure cookies are mandatory in these two profiles. Set ADMIN_EMAIL and ADMIN_PASSWORD only for an empty database. Readiness includes Redis, which currently serves as a connectivity check. No shared session or authorization data is stored there yet.

The CI definition runs tests, formatting, npm audit, Compose startup, browser validation, image build and Trivy scans. A workflow definition alone provides no release evidence. Do not expose this pilot to shared company traffic.
