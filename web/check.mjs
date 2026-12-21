import { chromium, expect } from "@playwright/test";
import { mkdir } from "node:fs/promises";
const browser = await chromium.launch({ channel: "chrome" });
try {
  await mkdir("../target/screens", { recursive: true });
  const p = await browser.newPage({ viewport: { width: 1440, height: 1000 } });
  const errors = [];
  p.on("pageerror", (e) => errors.push(e.message));
  await p.goto(process.env.PEOPLECORE_URL || "http://127.0.0.1:8080/");
  await expect(p.getByText("Welcome back, Aditya!")).toBeVisible();
  await p.screenshot({ path: "../target/screens/desktop.png" });
  await p.getByText("Quick add").click();
  await p.getByText("Add employee").click();
  await expect(p.getByRole("dialog")).toBeVisible();
  await p.keyboard.press("Escape");
  for (const title of [
    "Employees",
    "Departments",
    "Attendance",
    "Leave requests",
    "Job openings",
    "Candidates",
    "Interviews",
    "Payroll",
    "Performance",
    "Reports",
    "Audit log",
    "Dashboard",
  ]) {
    await p.locator("nav").getByTitle(title, { exact: true }).click();
    await expect(p.locator("header b")).toHaveText(title);
  }
  await p.setViewportSize({ width: 768, height: 1024 });
  await p.getByLabel("Dark mode").focus();
  await p.keyboard.press("Enter");
  await expect(p.locator("html")).toHaveAttribute("data-theme", "dark");
  expect(await p.evaluate(() => document.body.scrollWidth)).toBe(768);
  await p.screenshot({ path: "../target/screens/tablet.png" });
  await p.getByLabel("Dark mode").click();
  await p.setViewportSize({ width: 390, height: 850 });
  await p.screenshot({ path: "../target/screens/mobile.png" });
  expect(await p.evaluate(() => document.body.scrollWidth)).toBe(390);
  await p.getByLabel("Toggle navigation").click();
  await p.locator("nav").getByTitle("Employees", { exact: true }).click();
  await p.getByPlaceholder("Search employees").fill("Priya Sharma");
  await expect(p.locator("tbody tr")).toHaveCount(1);
  await p.evaluate(async () => {
    await navigator.serviceWorker.ready;
  });
  expect(
    await p.evaluate(async () =>
      (await (await caches.open("peoplecore-public-v1")).keys())
        .map((r) => new URL(r.url).pathname)
        .sort(),
    ),
  ).toEqual(["/icon.svg", "/offline.html"]);
  await p.context().setOffline(true);
  await p.reload();
  await expect(p.getByText("You’re offline")).toBeVisible();
  expect(errors).toEqual([]);
  console.log("Desktop, mobile and directory checks passed");
} finally {
  await browser.close();
}
