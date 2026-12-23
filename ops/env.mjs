// Node 22. Local development only. Parse data without executing shell commands.
import { randomBytes } from "node:crypto";
import { existsSync, readFileSync, writeFileSync } from "node:fs";
import { parseEnv } from "node:util";
import { spawn } from "node:child_process";
import { fileURLToPath } from "node:url";
import { resolve } from "node:path";

const root = fileURLToPath(new URL("../", import.meta.url));
const template = readFileSync(resolve(root, ".env.example"), "utf8");
const file = resolve(root, ".env");
const allowed = new Set(
  Object.keys(parseEnv(template.replace(/^# ([A-Z_]+=)/gm, "$1"))),
);

export function generate() {
  const keys = {
    DATABASE_PASSWORD: randomBytes(32).toString("hex"),
    REDIS_PASSWORD: randomBytes(32).toString("hex"),
    ADMIN_PASSWORD: randomBytes(24).toString("hex"),
    JWT_SECRET: randomBytes(32).toString("base64"),
    MFA_KEY: randomBytes(32).toString("base64"),
    MFA_SALT: randomBytes(16).toString("hex"),
  };
  return template.replace(/^([A-Z_]+)=$/gm, (line, key) =>
    Object.hasOwn(keys, key) ? line + keys[key] : line,
  );
}

export function settings(text) {
  const config = { PG_PORT: "5433", REDIS_PORT: "6380", ...parseEnv(text) };
  if (Object.keys(config).some((k) => !allowed.has(k)))
    throw Error("Unknown setting. Check .env.example.");
  if (config.LOCAL_DATABASE_PASSWORD)
    config.DATABASE_PASSWORD = config.LOCAL_DATABASE_PASSWORD;
  if (config.DATABASE_HOST && !config.LOCAL_DATABASE_PASSWORD)
    throw Error(
      "Set LOCAL_DATABASE_PASSWORD before starting local development.",
    );
  for (const key of ["DATABASE_PASSWORD", "REDIS_PASSWORD"]) {
    if (!config[key]?.trim()) throw Error("Missing " + key);
  }
  if (
    !!config.ADMIN_EMAIL !== !!config.ADMIN_PASSWORD ||
    (config.ADMIN_PASSWORD &&
      (config.ADMIN_PASSWORD.length < 14 ||
        Buffer.byteLength(config.ADMIN_PASSWORD) > 72))
  )
    throw Error("Check the administrator bootstrap pair.");
  for (const key of ["PG_PORT", "REDIS_PORT"]) {
    if (
      !/^\d+$/.test(config[key]) ||
      Number(config[key]) < 1 ||
      Number(config[key]) > 65535
    )
      throw Error("Invalid " + key);
  }
  if (Number(config.PG_PORT) === Number(config.REDIS_PORT))
    throw Error("Database ports must differ.");
  if (
    config.PEOPLECORE_STORAGE_BUCKET ||
    config.PEOPLECORE_STORAGE_REGION ||
    config.PEOPLECORE_STORAGE_ENDPOINT
  ) {
    if (!config.PEOPLECORE_STORAGE_BUCKET || !config.PEOPLECORE_STORAGE_REGION)
      throw Error("Private storage needs bucket and region.");
    if (config.PEOPLECORE_STORAGE_ENDPOINT) {
      const u = URL.parse(config.PEOPLECORE_STORAGE_ENDPOINT);
      if (
        !u ||
        u.protocol !== "https:" ||
        u.username ||
        u.password ||
        u.search ||
        u.hash
      )
        throw Error(
          "Use a private HTTPS storage endpoint without credentials.",
        );
    }
  }
  // Keep unrelated profile credentials out of the development JVM.
  const devKeys = [
    "PG_PORT",
    "REDIS_PORT",
    "DATABASE_PASSWORD",
    "REDIS_PASSWORD",
    "ADMIN_EMAIL",
    "ADMIN_PASSWORD",
    "PEOPLECORE_CLAMD_PORT",
    "PEOPLECORE_PROBE_PORT",
    "PEOPLECORE_PROBE_SECRET",
    "PEOPLECORE_STORAGE_BUCKET",
    "PEOPLECORE_STORAGE_REGION",
    "PEOPLECORE_STORAGE_ENDPOINT",
  ];
  if (config.PEOPLECORE_STORAGE_BUCKET)
    devKeys.push(
      "AWS_ACCESS_KEY_ID",
      "AWS_SECRET_ACCESS_KEY",
      "AWS_SESSION_TOKEN",
    );
  return Object.fromEntries(
    devKeys.filter((k) => config[k]).map((k) => [k, config[k]]),
  );
}

function main(command) {
  if (command === "init") {
    writeFileSync(file, generate(), { flag: "wx", mode: 0o600 });
    console.log("Created local .env. Keep this file private.");
    return;
  }
  if (!["check", "dev"].includes(command))
    throw Error("Use init, check or dev.");
  const config = settings(readFileSync(file, "utf8"));
  if (command === "check") {
    console.log(
      "Local development settings passed static checks. Connections were not tested.",
    );
    return;
  }
  const java = process.env.JAVA_HOME
    ? resolve(process.env.JAVA_HOME, "bin/java")
    : "java";
  const jar = resolve(root, "target/peoplecore-1.0.0.jar");
  if (!existsSync(jar)) throw Error("Build the Java package first.");
  const result = spawn(java, ["-jar", jar, "--spring.profiles.active=dev"], {
    cwd: root,
    stdio: "inherit",
    env: { ...config, ...process.env },
  });
  for (const signal of ["SIGINT", "SIGTERM"])
    process.on(signal, () => result.kill(signal));
  result.on("error", () => {
    console.error("Could not launch Java 21.");
    process.exitCode = 1;
  });
  result.on("exit", (code) => {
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
    console.error(e.code === "EEXIST" ? "Existing .env preserved." : e.message);
    process.exitCode = 1;
  }
}
