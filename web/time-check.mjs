import { chromium, expect } from "@playwright/test";
const url = process.env.TIME_TEST_URL;
if (url !== "http://127.0.0.1:18089/")
  throw Error("Use the isolated time demo");
const browser = await chromium.launch({ channel: "chrome" });
try {
  const p = await browser.newPage();
  const errors = [];
  p.on("pageerror", (e) => errors.push(e.message));
  await p.goto(url);
  await p.locator("nav").getByTitle("Attendance", { exact: true }).click();
  const button = (name) => p.getByRole("button", { name, exact: true });
  await expect(button("Check in")).toBeVisible({ timeout: 15000 });
  await p.setViewportSize({ width: 390, height: 850 });
  await p.context().setOffline(true);
  await p.waitForFunction(() => !navigator.onLine);
  await button("Check in").click();
  await expect(p.getByText(/Offline\. Reconnect/)).toBeVisible();
  await p.context().setOffline(false);
  await p.waitForFunction(() => navigator.onLine);
  await p.getByLabel("Work location").selectOption("Remote");
  for (const step of [
    "Check in",
    "Start break",
    "End break",
    "Check out",
    "Sessions",
  ])
    await button(step).click();
  await expect(p.locator("tbody")).toContainText("Remote");
  for (const tab of [
    "Daily report",
    "Roster",
    "Calendar",
    "Requests",
    "Cutoff",
  ]) {
    await button(tab).click();
    if (tab === "Roster" || tab === "Calendar")
      await p.locator(".timeOffice summary").click();
    expect(await p.evaluate(() => document.body.scrollWidth), tab).toBe(390);
  }
  await p.setViewportSize({ width: 1366, height: 900 });
  await button("Calendar").click();
  await p.locator(".timeOffice summary").click();
  const day = new Date(Date.now() + 86400000 * 5).toISOString().slice(0, 10);
  await p.locator("[name=day]").fill(day);
  const title = "Office day " + Date.now();
  await p.locator("[name=title]").fill(title);
  await button("Publish date").click();
  await expect(p.locator("tbody")).toContainText(title);
  const download = p.waitForEvent("download");
  await button("Export CSV").click();
  expect((await download).suggestedFilename()).toBe("Calendar.csv");
  expect(errors).toEqual([]);
  console.log("Offline, punches, mobile layouts, calendar and export passed");
} finally {
  await browser.close();
}
