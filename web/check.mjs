import { chromium, expect } from "@playwright/test";
import { mkdir } from "node:fs/promises";
const browser = await chromium.launch({ channel: "chrome" });
try {
  await mkdir("../target/screens", { recursive: true });
  const p = await browser.newPage({ viewport: { width: 1440, height: 1000 } });
  const errors = [];
  p.on("pageerror", (e) => errors.push(e.message));
  await p.goto("http://127.0.0.1:8080/");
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
  await p.setViewportSize({ width: 390, height: 850 });
  await p.screenshot({ path: "../target/screens/mobile.png" });
  expect(await p.evaluate(() => document.body.scrollWidth)).toBe(390);
  await p.getByLabel("Toggle navigation").click();
  await p.locator("nav").getByTitle("Employees", { exact: true }).click();
  await p.getByPlaceholder("Search employees").fill("Priya Sharma");
  await expect(p.locator("tbody tr")).toHaveCount(1);
  expect(errors).toEqual([]);
  console.log("Desktop, mobile and directory checks passed");
} finally {
  await browser.close();
}
