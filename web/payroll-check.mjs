import { chromium, expect } from "@playwright/test";
const url = process.env.PAYROLL_TEST_URL;
if (url !== "http://127.0.0.1:18091/")
  throw Error("Use an isolated payroll demo");
const browser = await chromium.launch({ channel: "chrome" });
try {
  const page = await browser.newPage({
    viewport: { width: 1400, height: 900 },
  });
  const errors = [];
  page.on("pageerror", (e) => errors.push(e.message));
  await page.goto(url);
  await page.locator("nav").getByTitle("Payroll", { exact: true }).click();
  const panel = page.locator(".payOffice");
  const click = (name) =>
    panel.getByRole("button", { name, exact: true }).click();
  const field = (k) => panel.locator('[name="' + k + '"]');
  const month = "2031-09";
  await click("Salary structures");
  await field("employee").selectOption({ index: 1 });
  await field("effective").fill(month);
  await field("basic").fill("12000");
  await field("housing").fill("1000");
  await click("Save structure");
  await expect(panel).toContainText("Revision 1");
  await click("Adjustments");
  await panel.getByLabel("Pay month").fill(month);
  await field("employee").selectOption({ index: 1 });
  await field("amount").fill("250");
  await click("Add adjustment");
  await expect(panel).toContainText("Reverse in");
  await click("Monthly preview");
  await click("Calculate preview");
  await expect(panel.locator("tbody")).toContainText("13,250");
  await panel.getByRole("checkbox").check();
  await click("Lock preview");
  await expect(panel.getByText("Open locked preview")).toBeVisible();
  await click("History");
  await click("View snapshot");
  await expect(panel.locator("tbody")).toContainText("13,250");
  await page.setViewportSize({ width: 390, height: 844 });
  for (const tab of [
    "Monthly preview",
    "Salary structures",
    "Adjustments",
    "Rule evidence",
    "History",
  ]) {
    await click(tab);
    if (tab === "Rule evidence") await panel.locator("summary").click();
    expect(await page.evaluate(() => document.body.scrollWidth), tab).toBe(390);
  }
  expect(errors).toEqual([]);
  console.log(
    "Payroll salary, adjustment, simulation lock, history and mobile checks passed",
  );
} finally {
  await browser.close();
}
