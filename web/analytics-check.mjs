import { chromium, expect } from "@playwright/test";
import { randomUUID } from "node:crypto";
import { readFile } from "node:fs/promises";
import { execFileSync } from "node:child_process";
const url = process.env.ANALYTICS_TEST_URL;
if (url !== "http://127.0.0.1:18096/")
  throw Error("Use the isolated analytics demo");
const browser = await chromium.launch({ channel: "chrome" });
try {
  const admin = await browser.newPage(),
    hr = await browser.newPage({ viewport: { width: 390, height: 844 } });
  const errors = [];
  for (const p of [admin, hr]) {
    p.on("pageerror", (e) => errors.push(e.message));
    p.setDefaultTimeout(10000);
  }
  const click = (p, name) =>
    p.getByRole("button", { name, exact: true }).click();
  await admin.goto(url);
  await expect(admin.locator("nav")).toBeVisible();
  const csrf = (await (await admin.request.get(url + "api/v1/session")).json())
    .csrf;
  const email = randomUUID() + "@example.test",
    password = randomUUID();
  const created = await admin.request.post(url + "api/v1/employees", {
    headers: { "X-CSRF-TOKEN": csrf },
    data: {
      name: "Report reader",
      department: "People",
      email,
      password,
      access_role: "HR",
      joined: "2025-01-01",
      title: "Staff",
    },
  });
  expect(created.status()).toBe(200);
  await admin.locator("nav").getByTitle("Reports", { exact: true }).click();
  const panel = admin.locator(".analytics");
  await panel.locator('[name="department"]').selectOption("People");
  await click(panel, "Generate report");
  await expect(
    panel.getByText("Simulated gross", { exact: true }),
  ).toBeVisible();
  const count = await panel.locator("tbody tr").count();
  expect(count).toBeGreaterThan(10);
  for (const format of ["CSV", "XLSX"]) {
    const file = admin.waitForEvent("download");
    await click(panel, "Download " + format);
    const path = await (await file).path();
    if (format === "CSV") {
      const text = await readFile(path, "utf8");
      expect(text.split("\r\n").length - 2).toBe(count);
      expect(text).toContain("Closing headcount");
    } else {
      const xml = execFileSync(
        "unzip",
        ["-p", path, "xl/worksheets/sheet1.xml"],
        { encoding: "utf8" },
      );
      expect(xml.match(/<row>/g).length).toBe(count + 1);
      expect(xml).toContain("Closing headcount");
    }
  }
  await click(panel, "Print / PDF");
  await expect(admin.locator(".reportPrint tbody tr")).toHaveCount(count);
  const pdf = await admin.pdf({ format: "A4" });
  expect(pdf.length).toBeGreaterThan(5000);
  await admin.keyboard.press("Escape");
  await click(panel, "Saved reports");
  await click(panel, "Enable daily reports");
  await click(panel, "Stop daily reports");
  await click(panel, "Open report");
  await expect(panel.locator("tbody tr")).toHaveCount(count);
  await hr.addInitScript(() => (sessionStorage.signedOut = "1"));
  await hr.goto(url);
  await hr.locator('[name="username"]').fill(email);
  await hr.locator('[name="password"]').fill(password);
  await click(hr, "Sign in");
  await click(hr, "Toggle navigation");
  await hr.locator("nav").getByTitle("Reports", { exact: true }).click();
  const view = hr.locator(".analytics");
  await click(view, "Generate report");
  await expect(view.getByText("Metric details")).toBeVisible();
  await expect(view.getByText("Simulated gross")).toHaveCount(0);
  await expect(view.getByText("Download CSV")).toHaveCount(0);
  expect(await hr.evaluate(() => document.body.scrollWidth)).toBe(390);
  expect(errors).toEqual([]);
  console.log(
    "Report, CSV, Excel and print rows reconciled:",
    count,
    "metrics. Schedule, history and HR mobile restrictions passed.",
  );
} finally {
  await browser.close();
}
