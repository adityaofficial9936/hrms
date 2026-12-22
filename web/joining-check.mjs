import { chromium, expect } from "@playwright/test";
import { randomUUID } from "node:crypto";
import { mkdir } from "node:fs/promises";
const url = process.env.JOINING_TEST_URL;
if (!/^http:\/\/127\.0\.0\.1:\d+\/$/.test(url || ""))
  throw Error("Use a disposable local demo");
const browser = await chromium.launch({ channel: "chrome" });
try {
  const page = await browser.newPage({
    viewport: { width: 1440, height: 960 },
  });
  page.setDefaultTimeout(8000);
  const errors = [];
  page.on("pageerror", (e) => errors.push(e.message));
  const click = (name) =>
    page.getByRole("button", { name, exact: true }).click();
  const nav = (name) =>
    page.locator("nav").getByTitle(name, { exact: true }).click();
  const tag = randomUUID().slice(0, 6),
    email = tag + "@example.test",
    name = "Jordan " + tag;
  await page.goto(url);
  await nav("Documents");
  const csrf = (await (await page.request.get(url + "api/v1/session")).json())
    .csrf;
  async function call(path, body, method = "POST") {
    const r = await page.request.fetch(url + "api/v1/" + path, {
      method,
      headers: { "X-CSRF-TOKEN": csrf },
      data: body,
    });
    expect(r.ok(), path).toBeTruthy();
  }
  async function workspace() {
    return (await page.request.get(url + "api/v1/workspace")).json();
  }
  const me = (await workspace()).me.id;
  await click("Upload document");
  await page.getByLabel("Title", { exact: true }).fill("Credential " + tag);
  await page.locator("select[name=employee]").selectOption(String(me));
  await page
    .locator("input[type=file]")
    .setInputFiles({
      name: "demo.txt",
      mimeType: "text/plain",
      buffer: Buffer.from("Sample qualification"),
    });
  await click("Upload file");
  await expect(
    page.getByText("Credential " + tag, { exact: true }),
  ).toBeVisible();
  const file = page.locator(".flowItem").filter({ hasText: tag });
  await expect(file).toContainText("Quarantined");
  await expect(file.getByText("Download")).toHaveCount(0);
  await click("History for Credential " + tag);
  await expect(page.getByText("Quarantined", { exact: true })).toBeVisible();
  await click("Close panel");
  await call("jobs", {
    title: "Starter " + tag,
    department: "People",
    location: "Remote",
  });
  const job = (await workspace()).jobs.find(
    (j) => j.title === "Starter " + tag,
  );
  await call("applications/manual", { job: job.id, email, name });
  const candidate = (await workspace()).applications.find(
    (a) => a.email === email,
  );
  const future = (n) => new Date(Date.now() + 86400000 * n).toISOString();
  for (const stage of [
    "Under Review",
    "Shortlisted",
    "Interview",
    "Selected",
    "Offer Accepted",
    "Onboarding",
  ])
    await call(
      "applications/" + candidate.id + "/status",
      { stage, interview: future(2).slice(0, 16) },
      "PATCH",
    );
  await page.reload();
  await nav("Onboarding");
  await click("New template");
  await page.getByLabel("Template name").fill("Induction " + tag);
  await page.locator("select[name=department]").selectOption("People");
  await page
    .getByLabel("Employment agreement")
    .fill("Example employment agreement");
  await page.getByLabel("Company policy").fill("Example handbook");
  await page.getByLabel("HR task").fill("Prepare induction");
  await page.getByLabel("IT task").fill("Allocate laptop");
  await click("Create template");
  await expect(page.getByText("Template created.")).toBeVisible();
  const hires = async () =>
    page.locator(".tabs").getByText("New hires").click();
  await hires();
  const entry = page.locator(".flowItem").filter({ hasText: name });
  await entry.getByText("Start plan").click();
  await page
    .locator("select[name=template]")
    .selectOption({ label: "Induction " + tag });
  for (const k of ["hr", "it", "buddy"])
    await page.locator("select[name=" + k + "]").selectOption(String(me));
  await page.getByLabel("Equipment allocation").fill("Laptop");
  await page.locator("[name=induction]").fill(future(3).slice(0, 16));
  await page.getByLabel("Probation end").fill(future(90).slice(0, 10));
  await click("Assign plan");
  await page.locator("input[type=checkbox]").check();
  await click("Record acceptance");
  await expect(page.getByText("Terms accepted")).toBeVisible();
  await click("My tasks");
  for (let i = 2; i > 0; i--) {
    const tasks = entry.getByText("Mark complete");
    await expect(tasks).toHaveCount(i);
    await tasks.first().click();
  }
  await expect(entry.getByText("Completed", { exact: true })).toHaveCount(2);
  await hires();
  await entry.getByText("View plan").click();
  await mkdir("../target/screens", { recursive: true });
  await page.screenshot({ path: "../target/screens/onboarding.png" });
  await page.getByLabel("Initial password").fill(randomUUID());
  await click("Create employee");
  await expect(page.getByText("Employee created.")).toBeVisible();
  expect(
    (await workspace()).employees.filter((e) => e.email === email),
  ).toHaveLength(1);
  await nav("Documents");
  await expect(
    page.getByText("Joining agreement and policy", { exact: true }).first(),
  ).toBeVisible();
  await page.setViewportSize({ width: 390, height: 844 });
  expect(
    await page.evaluate(() => document.documentElement.scrollWidth),
  ).toBeLessThanOrEqual(390);
  await page.screenshot({
    path: "../target/screens/documents-mobile.png",
    fullPage: true,
  });
  expect(errors).toEqual([]);
  console.log(
    "Quarantine, document history, joining tasks, acknowledgement, conversion and mobile files passed",
  );
} finally {
  await browser.close();
}
