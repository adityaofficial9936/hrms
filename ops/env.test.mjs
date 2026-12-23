import { test } from "node:test";
import assert from "node:assert/strict";
import { parseEnv } from "node:util";
import { generate, settings } from "./env.mjs";

test("independent secrets with safe local defaults", () => {
  const a = parseEnv(generate()),
    b = parseEnv(generate());
  const names = [
    "ADMIN_PASSWORD",
    "DATABASE_PASSWORD",
    "REDIS_PASSWORD",
    "JWT_SECRET",
    "MFA_KEY",
    "MFA_SALT",
  ];
  assert.equal(new Set(names.map((k) => a[k])).size, names.length);
  for (const k of names) assert.ok(a[k] && a[k] !== b[k]);
  for (const k of ["JWT_SECRET", "MFA_KEY"])
    assert.equal(Buffer.from(a[k], "base64").length, 32);
  assert.equal(a.PEOPLECORE_PROBE_PORT, "0");
  assert.equal(a.PEOPLECORE_ALERT_MAIL, "false");
});
test("development excludes credentials for other profiles and providers", () => {
  const values = settings(
    generate() +
      "\nSMTP_PASSWORD=unused\nAWS_SECRET_ACCESS_KEY=unused\nCLOUDINARY_API_SECRET=unused\n",
  );
  for (const k of [
    "SMTP_PASSWORD",
    "AWS_SECRET_ACCESS_KEY",
    "CLOUDINARY_API_SECRET",
    "JWT_SECRET",
    "MFA_KEY",
    "MIGRATION_PASSWORD",
  ])
    assert.ok(!(k in values));
  assert.ok(values.DATABASE_PASSWORD && values.REDIS_PASSWORD);
});
test("reject incomplete settings and executable overrides", () => {
  for (const entry of [
    "REDIS_PASSWORD=",
    "DATABASE_PASSWORD=",
    "PG_PORT=6380",
    "ADMIN_EMAIL=",
    "NODE_OPTIONS=unused",
    "VITE_DATABASE_PASSWORD=unused",
    "PEOPLECORE_STORAGE_REGION=test",
  ]) {
    assert.throws(() => settings(generate() + "\n" + entry));
  }
});
test("custom object storage requires HTTPS without embedded credentials", () => {
  const text =
    generate() +
    "\nPEOPLECORE_STORAGE_BUCKET=private\nPEOPLECORE_STORAGE_REGION=local\nPEOPLECORE_STORAGE_ENDPOINT=";
  for (const url of [
    "http://example.test",
    "https://user@example.test",
    "https://example.test/?token=unused",
  ])
    assert.throws(() => settings(text + url));
  assert.equal(
    settings(text + "https://objects.example.test").PEOPLECORE_STORAGE_BUCKET,
    "private",
  );
});

test("local development uses a separate password for remote configurations", () => {
  const remote = generate() + "\nDATABASE_HOST=db.example.test\n";
  assert.throws(() => settings(remote), /LOCAL_DATABASE_PASSWORD/);
  const local = parseEnv(generate()).DATABASE_PASSWORD;
  const dev = settings(remote + "LOCAL_DATABASE_PASSWORD=" + local);
  assert.ok(dev.DATABASE_PASSWORD === local);
  assert.ok(!("DATABASE_HOST" in dev));
});
