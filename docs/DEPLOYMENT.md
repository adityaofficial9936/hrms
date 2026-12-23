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

Use PostgreSQL for employee relationships, transactions, Flyway schema updates and shared tenant policies. MongoDB is not required. Compose provisions PostgreSQL and Redis. The application runs on the host with Java 21. The demo launcher remains isolated on H2.

Run `node ops/env.mjs init` once on a new checkout with Node 22.16. It creates a private root .env from [.env.example](../.env.example) and refuses to overwrite existing settings. Keep the local file out of Git, web and image builds. The generator creates independent credentials for development. Store production secrets in a managed secret store and inject only the active profile's values at runtime. Never reuse these local values for another environment.

After building the frontend and Java package, run from the repository root with Docker Compose available.

```sh
node ops/env.mjs check
docker compose up -d --wait
node ops/env.mjs dev
```

The dev launcher parses the file without executing shell code. It forwards only development settings from the file. Existing process variables take precedence. The check validates the file only. Do not source the entire file into a shell. Use simple literal values and quote values containing special characters. The generated admin password applies only to an empty development database. Remove both admin fields after bootstrap. Changing a file does not rotate an existing database or administrator password.

### Integration settings

|Service|Configuration and scope|
|---|---|
|PostgreSQL|Dev uses loopback, PG_PORT and DATABASE_PASSWORD with the peoplecore user and database. Other profiles need DATABASE_URL. Shared fixes the runtime user to peoplecore_app and requires a separate migration owner.|
|Redis|Dev uses REDIS_PORT and REDIS_PASSWORD. Staging and prod use REDIS_HOST, REDIS_PASSWORD and optionally SPRING_DATA_REDIS_PORT.|
|SMTP and identity|[Shared profile](SHARED.md) requires SMTP settings, JWT_SECRET, MFA_KEY and MFA_SALT. Keep the keys stable. Optional notification mail stays off.|
|Private storage|[S3-compatible storage](JOINING.md) uses PEOPLECORE_STORAGE_BUCKET, PEOPLECORE_STORAGE_REGION and optionally an HTTPS endpoint. Standard AWS SDK credentials apply. Turning on storage does not migrate existing documents.|
|ClamAV|PEOPLECORE_CLAMD_PORT selects the loopback scanner. Zero keeps unscanned documents quarantined.|
|Signed tests|[Loopback receiver](INTEGRATIONS.md) requires both PEOPLECORE_PROBE_PORT and PEOPLECORE_PROBE_SECRET. Leave disabled unless explicitly testing.|
|Cloudinary|Reserved placeholders only. No Cloudinary client, upload path or external data sharing has been enabled. Do not enter credentials until a specific media scope is approved.|

For shared, staging and prod, inject the listed variables through the runtime environment. Spring does not automatically load this local file. No external AI, payment, calendar or messaging connector is required to start development.

Use http://127.0.0.1:8080 and sign in with the bootstrap account. Stop Java before docker compose down. The development ports default to 5433 and 6380 on loopback. Keep the demo and dev processes on separate ports if running both.

Select exactly one of dev, staging, prod or demo. The unprofiled legacy pilot remains available with PostgreSQL and secure cookies. Staging and prod require DATABASE_URL with sslmode=verify-full, DATABASE_USER, DATABASE_PASSWORD, REDIS_HOST and REDIS_PASSWORD. Configure the trusted certificates for each endpoint and SPRING_DATA_REDIS_PORT when needed. Redis TLS and secure cookies are mandatory in these two profiles. Set ADMIN_EMAIL and ADMIN_PASSWORD only for an empty database. Readiness includes Redis, which currently serves as a connectivity check. No shared session or authorization data is stored there yet.

The CI definition runs tests, formatting, npm audit, Compose startup, browser validation, image build and Trivy scans. A workflow definition alone provides no release evidence. Do not expose this pilot to shared company traffic.
