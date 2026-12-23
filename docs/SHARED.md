# Phase 2 · Shared workspaces

Use a fresh, disposable PostgreSQL database for evaluation. Shared mode is opt-in. The original loopback demo, dev, staging, prod and default profiles retain their single-company authentication paths. Never run a legacy profile against a shared database. Never enable shared mode by combining profiles.

## Operator setup

1. Use a dedicated database and a migration owner with DDL privileges. In that database provision a separate login named peoplecore_app with a generated password. Give it no memberships, superuser, database creation, role creation or row-security bypass privileges. Do not make it the schema or database owner. The migration grants the application privileges.
2. Set the variables below through an isolated secret store. Keep them out of Git and shell history. Use the same values on subsequent starts. Changing the MFA key or salt without a re-encryption plan will prevent enrolled accounts from signing in.
3. Build the web bundle and JAR per README. Start with `java -jar target/peoplecore-1.0.0.jar --spring.profiles.active=shared`. The listener defaults to loopback. Use HTTPS with a trusted proxy for any network access. The profile requires secure cookies.
4. With the migration owner, run a provisioning transaction for each fictional company. The function is unavailable to the application login. Use an address you control on the configured SMTP service for an actual sign-in. The example address below is deliberately undeliverable.

```sql
BEGIN;
SELECT provision_company('north-demo','North Demo','owner@example.test','Sample Owner');
COMMIT;
```

5. Choose **Activate account**, verify the eight-digit code and set a password of at least 14 characters and at most 72 UTF-8 bytes. Subsequent logins require password and email code. Add a second company with the same verified email to test switching. Company names appear above the sidebar navigation. New employees activate through the same screen. An administrator cannot choose a shared account password.
6. Use the account menu to enroll an authenticator, view recent security history, review sessions or sign out everywhere. Enrolling revokes other sessions. Thereafter both login and password recovery require the authenticator code. Lost authenticators require manual intervention. A reviewed recovery workflow is pending. Use synthetic accounts only.

|Setting|Purpose|
|---|---|
|DATABASE_URL|JDBC PostgreSQL URL with sslmode=verify-full, or exact numeric loopback host and port for disposable local tests|
|DATABASE_PASSWORD|Password for the fixed peoplecore_app login|
|MIGRATION_USER, MIGRATION_PASSWORD|Separate Flyway owner on the same database|
|SMTP_HOST, SMTP_PORT, SMTP_USER, SMTP_PASSWORD, SMTP_FROM|Authenticated mail with mandatory STARTTLS. Port defaults to 587. Use SMTP_FROM for the authorized sender when the login is not an email address.|
|JWT_SECRET|Independent Base64-encoded random signing key of at least 32 bytes|
|MFA_KEY, MFA_SALT|Separate Base64-encoded random key of at least 32 bytes and a random hex salt of at least 16 bytes|

## Data boundary

V3 adds companies, global accounts, memberships, challenges, role grants, session families, refresh digests and security events. The original nine business tables use tenant_id with default active_company(), forced PostgreSQL row policies and scoped references. The global control tables rely on application checks. Authentication resolves a membership and active employee using the signed session and verifies the role again inside the business transaction. Public careers uses a published company slug. Missing company context yields no business rows. Tenant context is set only for the current transaction. Audit tables grant no update or delete to the runtime role. V4 adds encrypted authenticator enrollment and a replay counter. V5 and V6 extend coverage to five [workforce tables](WORKFORCE.md). V7 and V8 extend [approvals and notifications](APPROVALS.md) to six more tables. V9 through V12 add [hiring and assessment records](RECRUITMENT.md). V13 and V14 add [documents and joining records](JOINING.md). V15 and V16 add [attendance and scheduling](TIME.md). V17 and V18 add [leave policies and a movement ledger](LEAVE.md). V19 and V20 add five [payroll simulation tables](PAYROLL.md). V21 and V22 add six [performance and learning tables](DEVELOPMENT.md). V23 and V24 add ten [operations tables](OPERATIONS.md). V25 and V26 link reimbursements to payroll previews within a company. V27 and V28 add five [portal, support and engagement tables](PORTALS.md). V29 and V30 add five [lifecycle tables](LIFECYCLE.md). V31 and V32 add two [analytics tables](ANALYTICS.md). V33 and V34 add five [subscription and support tables](SUBSCRIPTIONS.md) and operator controls. V35 and V36 add three [integration tables](INTEGRATIONS.md). Startup checks 79 protected tables.

V3 refuses populated pilot records. A legacy import requires a separate reviewed mapping and reconciliation. Existing H2 data stays in place. The private storage adapter requires live bucket validation. Tenant data caching and privileged support access remain outside verified coverage. Operators with database privileges are a separate trust boundary. Protect database credentials and restrict direct access. Application processes still receive migration credentials at startup. Separate migration jobs and key rotation are pending.

## Verification

For a dedicated test database with the roles and variables above, build web first and run the following. The tests provision disposable company records and leave them in that database. Use no customer data. The test mailer captures codes in process and sends no messages externally.

```sh
./mvnw -B test -Dshared.integration=true -Dshared.browser=true -Dtest=SharedTest
```

The suite uses a one-connection runtime pool and Chrome. It covers dual memberships, switching to a lower role, access revocation, suspension, cross-company writes and joins, CSRF, refresh replay, password recovery, lockout, authenticator enrollment and replay, session logout and public jobs. The suite is separate from default pilot verification. The hosted CI job provisions a dedicated PostgreSQL database.

## Release limits

Use only for evaluation. Live SMTP, provider security, hosted CI, independent security review and production rollout remain unverified. IP limiting and CSRF sessions are local to one JVM. No cross-instance guarantee is claimed. SMTP is synchronous. Messages, account recovery and enrollment need abuse and delivery review. No automated invitation delivery, custom roles, delegated grants, SSO, tenant-specific password policy, key rotation or audited platform support workflow yet. Fixed role permissions are shared policy defaults. The legacy workspace snapshot and client exports remain subject to separate scalability and privacy review.

## V37 · Shared runtime update permissions

This shared-only migration replaces UPDATE on 26 entire tables with column grants for the current application writes. It preserves SELECT, INSERT, DELETE and existing column grants on other tables. New columns do not automatically become writable. Include a reviewed grant when adding a new write path.

The runtime login cannot update tenant_id, employees.access_role or employees.password_hash. Shared password changes, recovery and MFA use accounts. Role assignment during employee creation still requires application authorization. The migration does not constrain INSERT values or replace tenant and authorization checks. Any remaining effective UPDATE privilege on a protected column aborts the transaction. Inspect inherited grants and ownership before retrying a failed migration.

The shared profile runs Flyway on startup. Do not start a V37 build against a remote shared database without separate migration approval. Review the target branch and role credentials first. The V36 development inventory and prior demo release are historical evidence only.

## Neon development launcher

Use Node 22.16+ and a Java 21 JDK. The local launcher expects a current packaged application at .tools/peoplecore-neon-dev.jar. After building the frontend and running Maven verify in a clean checkout, copy the resulting target/peoplecore-1.0.0.jar to that path. The earlier release archive lacks the V37 validation guard.

Use an owner-only root .env with the five NEON_DEV_DATABASE_* entries for the approved direct development endpoint. The launcher pins the host, database, peoplecore_app account and TLS settings. MIGRATION_USER must be neondb_owner. Supply the development owner's separate MIGRATION_PASSWORD and the existing JWT_SECRET, MFA_KEY and MFA_SALT. The launcher ignores the default connection URL. Keep the owner password out of connection strings and shell history. Never reuse disclosed credentials.

Configure SMTP_HOST, SMTP_PORT (usually 587), SMTP_USER (login), SMTP_PASSWORD and SMTP_FROM (authorized bare sender email) for authenticated STARTTLS. For Resend use SMTP_USER=resend and configure SMTP_FROM separately. If SMTP_FROM is omitted, the login must be an authorized email address. Quote literal values containing spaces or #. Keep credentials in .env and never paste them into chat. Account activation, recovery and sign-in can send real mail. Notification email is disabled. Scheduled workers start after 24 hours. Stop the evaluation before that point if background processing is unwanted.

Run `node ops/neon-dev.mjs check` for offline settings validation. With explicit connection approval, `node ops/neon-dev.mjs start` starts the shared application on loopback port 8081 with validation-only Flyway. It checks V37 and refuses pending or inconsistent migrations. The normal shared launcher still applies migrations. The validation setting does not prevent application writes. Readiness at /actuator/health/readiness checks the application and database, not SMTP delivery. Successful authentication also needs a provisioned company and working email.
