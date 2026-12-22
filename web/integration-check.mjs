import { chromium, expect } from "@playwright/test";
const url = process.env.INTEGRATION_TEST_URL;
if (url !== "http://127.0.0.1:18098/")
  throw Error("Requires disposable integration demo");
const browser = await chromium.launch({ channel: "chrome" });
try {
  const p = await browser.newPage();
  p.setDefaultTimeout(9000);
  const click = (name) => p.getByRole("button", { name, exact: true }).click();
  const visit = (name) =>
    p.locator("nav").getByTitle(name, { exact: true }).click();
  await p.goto(url);
  await visit("Integrations");
  await expect(p.getByText("Disabled", { exact: true })).toBeVisible();
  await click("Status keys");
  await p.locator("[name=label]").fill("Health check");
  await click("Issue key");
  const secret = p.getByLabel("One-time secret");
  const key = await secret.inputValue();
  const status = async () =>
    (
      await p.request.get(url + "api/v1/integrations/status", {
        headers: { "X-Company": "local", "X-Status-Key": key },
      })
    ).status();
  expect(await status()).toBe(200);
  await click("Dismiss key");
  await expect(secret).toHaveCount(0);
  await p.reload();
  await visit("Integrations");
  await click("Status keys");
  await expect(secret).toHaveCount(0);
  await p.getByText("Revoke key", { exact: true }).click();
  await click("Confirm revocation");
  await expect.poll(status).toBe(401);
  await visit("Drafts");
  for (const [name, value] of Object.entries({
    title: "Engineer",
    skill: "Java",
    work: "Build services",
  }))
    await p.locator("[name=" + name + "]").fill(value);
  await click("Create draft");
  const draft = p.locator("textarea").last();
  await expect(draft).toHaveValue(/Engineer/);
  await draft.fill("Edited");
  await p.setViewportSize({ width: 390, height: 844 });
  expect(await p.evaluate(() => document.body.scrollWidth)).toBe(390);
  await click("Discard draft");
  console.log("Integration and recruitment checks passed");
} finally {
  await browser.close();
}
