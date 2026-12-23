import { chromium, expect } from "@playwright/test";
const [, , stage, marker] = process.argv;
if (!["seed", "verify"].includes(stage) || !/^Drill [0-9a-f]{12}$/.test(marker))
  throw Error("Requires an isolated rehearsal");
const browser = await chromium.launch({ channel: "chrome" });
try {
  const p = await browser.newPage();
  await p.goto("http://127.0.0.1:18102/");
  await p.locator("nav").getByTitle("Organization", { exact: true }).click();
  if (stage === "seed") {
    await p.getByRole("button", { name: "Company settings" }).click();
    await p.getByLabel("Company display name").fill(marker);
    await p.getByRole("button", { name: "Save changes" }).click();
  }
  await expect(
    p.getByRole("heading", { name: marker, exact: true }),
  ).toBeVisible();
} finally {
  await browser.close();
}
