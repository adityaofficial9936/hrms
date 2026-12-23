import test from "node:test";
import assert from "node:assert/strict";
import { randomBytes } from "node:crypto";
import { neonSettings } from "./neon-dev.mjs";
import { generate } from "./env.mjs";
const host = "ep-sweet-sun-bnojrzrx.c-10.us-east-2.aws.neon.tech";
const password = () => randomBytes(32).toString("hex");
const app = password(),
  owner = password();
const fixture =
  generate() +
  [
    "NEON_DEV_DATABASE_HOST=" + host,
    "NEON_DEV_DATABASE_NAME=neondb",
    "NEON_DEV_DATABASE_USER=peoplecore_app",
    "NEON_DEV_DATABASE_PASSWORD=" + app,
    "NEON_DEV_DATABASE_URL=jdbc:postgresql://" +
      host +
      ":5432/neondb?sslmode=verify-full&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory&channelBinding=require&connectTimeout=15&socketTimeout=30",
    "MIGRATION_USER=neondb_owner",
    "MIGRATION_PASSWORD=" + owner,
    "SMTP_HOST=smtp.example.test",
    "SMTP_USER=sender@example.test",
    "SMTP_PASSWORD=" + password(),
    "DATABASE_URL=jdbc:postgresql://wrong-host.invalid/db",
    "SPRING_APPLICATION_JSON=ignored",
    "JAVA_TOOL_OPTIONS=ignored",
    "",
  ].join("\n");
test("isolates runtime, migration and default settings", () => {
  const c = neonSettings(fixture);
  assert.ok(c.DATABASE_PASSWORD === app && c.MIGRATION_PASSWORD === owner);
  assert.equal(c.DATABASE_USER, "peoplecore_app");
  assert.ok(c.DATABASE_URL.includes(host));
  for (const name of [
    "SPRING_APPLICATION_JSON",
    "JAVA_TOOL_OPTIONS",
    "ADMIN_PASSWORD",
    "REDIS_PASSWORD",
  ])
    assert.ok(!(name in c));
});
test("rejects wrong target, weaker TLS or unsafe settings", () => {
  for (const [from, to] of [
    [host, "other.invalid"],
    ["verify-full", "require"],
    ["channelBinding=require", "channelBinding=disable"],
    ["socketTimeout=30", "socketTimeout=30&sslmode=disable"],
  ]) {
    assert.throws(() => neonSettings(fixture.replaceAll(from, to)), /endpoint/);
  }
});
test("rejects missing SMTP, implicit TLS port and reused owner password", () => {
  for (const value of [
    "SMTP_HOST=",
    "SMTP_USER=",
    "SMTP_PASSWORD=YOUR_PASSWORD",
    "SMTP_PORT=465",
    "MIGRATION_PASSWORD=" + app,
    "MIGRATION_USER=peoplecore_app",
    "MIGRATION_PASSWORD=",
  ])
    assert.throws(() => neonSettings(fixture + value));
});
test("keeps the SMTP login separate from the authorized sender", () => {
  const login = fixture + "SMTP_USER=resend\n";
  assert.throws(() => neonSettings(login), /sender/);
  const config = neonSettings(login + "SMTP_FROM=hr@example.test");
  assert.equal(config.SMTP_USER, "resend");
  assert.equal(config.SMTP_FROM, "hr@example.test");
  const legacy = neonSettings(fixture);
  assert.equal(legacy.SMTP_FROM, legacy.SMTP_USER);
  for (const bad of [
    "invalid",
    "a@example.test,b@example.test",
    '"a@example.test\nBcc: x@example.test"',
  ])
    assert.throws(() => neonSettings(login + "SMTP_FROM=" + bad), /sender/);
});
