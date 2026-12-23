// Dedicated local launcher. Never fall back to the default database or shell secrets.
import { parseEnv } from "node:util";
import { readFileSync, lstatSync, existsSync } from "node:fs";
import { spawn, execFileSync } from "node:child_process";
import { resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { isIP } from "node:net";
const root = fileURLToPath(new URL("../", import.meta.url));
const endpoint = "ep-sweet-sun-bnojrzrx.c-10.us-east-2.aws.neon.tech";
const direct =
  "jdbc:postgresql://" +
  endpoint +
  ":5432/neondb?sslmode=verify-full&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory&channelBinding=require&connectTimeout=15&socketTimeout=30";

export function neonSettings(text) {
  const c = parseEnv(text);
  if (
    c.NEON_DEV_DATABASE_HOST !== endpoint ||
    c.NEON_DEV_DATABASE_NAME !== "neondb" ||
    c.NEON_DEV_DATABASE_URL !== direct ||
    c.NEON_DEV_DATABASE_USER !== "peoplecore_app"
  )
    throw Error(
      "Expected the verified development endpoint, JDBC TLS settings and restricted role.",
    );
  const keys = [
    "NEON_DEV_DATABASE_PASSWORD",
    "MIGRATION_USER",
    "MIGRATION_PASSWORD",
    "JWT_SECRET",
    "MFA_KEY",
    "MFA_SALT",
    "SMTP_HOST",
    "SMTP_PORT",
    "SMTP_USER",
    "SMTP_PASSWORD",
  ];
  const missing = keys.filter(
    (k) => !c[k]?.trim() || /^(YOUR_|CHANGE_ME|<)/i.test(c[k]),
  );
  if (missing.length)
    throw Error("Missing or placeholder settings: " + missing.join(", "));
  if (
    c.MIGRATION_USER !== "neondb_owner" ||
    c.MIGRATION_PASSWORD === c.NEON_DEV_DATABASE_PASSWORD
  )
    throw Error("Separate development migration credentials required.");
  const validKey = (k) =>
    Buffer.from(k, "base64").length >= 32 &&
    Buffer.from(k, "base64").toString("base64") === k;
  if (
    !validKey(c.JWT_SECRET) ||
    !validKey(c.MFA_KEY) ||
    c.JWT_SECRET === c.MFA_KEY ||
    !/^([0-9a-f]{2}){16,}$/i.test(c.MFA_SALT)
  )
    throw Error("Check JWT and MFA settings.");
  const sender = c.SMTP_FROM?.trim() || c.SMTP_USER;
  if (
    !/^[a-z0-9.-]+$/i.test(c.SMTP_HOST) ||
    !c.SMTP_HOST.includes(".") ||
    isIP(c.SMTP_HOST) ||
    !/^\d+$/.test(c.SMTP_PORT) ||
    Number(c.SMTP_PORT) < 1 ||
    Number(c.SMTP_PORT) > 65535 ||
    Number(c.SMTP_PORT) === 465 ||
    /[\r\n]/.test(c.SMTP_USER) ||
    !/^[^\s@<>,;:]+@[^\s@<>,;:]+\.[^\s@<>,;:]+$/.test(sender)
  )
    throw Error(
      "Use a DNS hostname, STARTTLS port (usually 587) and authorized sender address.",
    );
  return {
    DATABASE_URL: direct,
    DATABASE_USER: c.NEON_DEV_DATABASE_USER,
    DATABASE_PASSWORD: c.NEON_DEV_DATABASE_PASSWORD,
    MIGRATION_USER: c.MIGRATION_USER,
    MIGRATION_PASSWORD: c.MIGRATION_PASSWORD,
    JWT_SECRET: c.JWT_SECRET,
    MFA_KEY: c.MFA_KEY,
    MFA_SALT: c.MFA_SALT,
    SMTP_HOST: c.SMTP_HOST,
    SMTP_PORT: c.SMTP_PORT,
    SMTP_USER: c.SMTP_USER,
    SMTP_FROM: sender,
    SMTP_PASSWORD: c.SMTP_PASSWORD,
  };
}

function main(command) {
  if (!["check", "start"].includes(command)) throw Error("Use check or start.");
  const path = resolve(root, ".env"),
    stat = lstatSync(path);
  if (!stat.isFile() || (stat.mode & 0o077) !== 0)
    throw Error("A private, owner-only .env is required.");
  const config = neonSettings(readFileSync(path, "utf8"));
  if (command === "check") {
    console.log("Offline configuration check passed. No connection made.");
    return;
  }
  const jar = resolve(root, ".tools/peoplecore-neon-dev.jar");
  if (!existsSync(jar))
    throw Error("Build the dedicated Neon development JAR first.");
  const java = resolve(
    process.env.JAVA_HOME ||
      resolve(root, ".tools/amazon-corretto-21.jdk/Contents/Home"),
    "bin/java",
  );
  const contents = execFileSync(resolve(java, "../jar"), ["tf", jar], {
    encoding: "utf8",
  });
  if (
    !contents.includes(
      "BOOT-INF/classes/com/peoplecore/identity/SharedValidation.class\n",
    ) ||
    !contents.includes(
      "BOOT-INF/classes/db/shared/V37__restrict_sensitive_column_updates.sql\n",
    )
  )
    throw Error("Use a JAR with the V37 validation guard.");
  const child = spawn(
    java,
    [
      "-jar",
      jar,
      "--spring.config.location=classpath:/",
      "--spring.profiles.active=shared",
      "--peoplecore.validate-only=true",
      "--server.address=127.0.0.1",
      "--server.port=8081",
      "--peoplecore.alert-mail=false",
      "--peoplecore.worker-delay=86400000",
    ],
    { cwd: root, stdio: "inherit", env: { ...config, PATH: process.env.PATH } },
  );
  for (const signal of ["SIGINT", "SIGTERM"])
    process.on(signal, () => child.kill(signal));
  child.on("error", () => {
    console.error("Unable to launch Java 21.");
    process.exitCode = 1;
  });
  child.on("exit", (code) => {
    process.exitCode = code ?? 1;
  });
}
if (
  process.argv[1] &&
  resolve(process.argv[1]) === fileURLToPath(import.meta.url)
) {
  try {
    main(process.argv[2]);
  } catch (e) {
    console.error(e.message);
    process.exitCode = 1;
  }
}
