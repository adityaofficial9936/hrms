import { chromium, expect } from "@playwright/test";
import { mkdir } from "node:fs/promises";
const url = process.env.WORKFORCE_TEST_URL;
if (!/^http:\/\/127\.0\.0\.1:\d+\/$/.test(url || ""))
  throw Error("Set WORKFORCE_TEST_URL to a disposable local demo");
const browser = await chromium.launch({ channel: "chrome" });
try {
  const p = await browser.newPage({ viewport: { width: 1440, height: 960 } });
  p.setDefaultTimeout(8000);
  const errors = [];
  p.on("pageerror", (e) => errors.push(e.message));
  await p.goto(url);
  await mkdir("../target/screens", { recursive: true });
  const navigate = (title) =>
    p.locator("nav").getByTitle(title, { exact: true }).click();
  const click = (name) => p.getByRole("button", { name, exact: true }).click();
  const dialog = p.getByRole("dialog");
  await navigate("Organization");
  await click("Company settings");
  await p.getByLabel("Company display name").fill("North Studio");
  await click("Save changes");
  await expect(p.getByRole("heading", { name: "North Studio" })).toBeVisible();
  await click("Add office");
  await p.getByLabel("Office name").fill("Mumbai");
  await p.getByLabel("Address").fill("Studio 4");
  await click("Save changes");
  await expect(p.getByText("Studio 4")).toBeVisible();
  await p.screenshot({ path: "../target/screens/organization.png" });
  await navigate("Employees");
  await click("Import CSV");
  await p
    .locator("input[type=file]")
    .setInputFiles({
      name: "people.csv",
      mimeType: "text/csv",
      buffer: Buffer.from(
        "name,email,department,title,joined\nTest Member,test.member@example.test,People,Associate,2026-01-01",
      ),
    });
  await expect(dialog.locator("pre")).toContainText("Test Member");
  await click("Import employees");
  await expect(p.getByRole("status")).toContainText("imported");
  const row = p.locator("tbody tr").filter({ hasText: "Test Member" });
  await row.getByTitle("Assign", { exact: true }).click();
  await dialog.locator("select[name=manager_id]").selectOption("1");
  await dialog.locator("select[name=office]").selectOption("Mumbai");
  await click("Save assignment");
  await expect(row).toContainText("Aditya Yadav");
  await row.locator(".profileLink").click();
  await expect(dialog).toContainText("Mumbai");
  await click("History");
  await expect(dialog).toContainText("Reports to Aditya Yadav");
  await p.keyboard.press("Escape");
  await p.screenshot({ path: "../target/screens/employees.png" });
  await navigate("Organization");
  await p.getByPlaceholder("Find a team member").fill("Aditya");
  await click("1 direct report");
  await expect(p.locator(".tree")).toContainText("Test Member");
  await p.setViewportSize({ width: 390, height: 850 });
  expect(await p.evaluate(() => document.body.scrollWidth)).toBe(390);
  await p.screenshot({ path: "../target/screens/organization-mobile.png" });
  expect(errors).toEqual([]);
  console.log(
    "Company settings, office, import, reporting, profile history and mobile checks passed",
  );
} finally {
  await browser.close();
}
