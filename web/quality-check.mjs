import { chromium, expect } from "@playwright/test";
const url = "http://127.0.0.1:18099/";
const browser = await chromium.launch({ channel: "chrome" });
try {
  const p = await browser.newPage();
  p.setDefaultTimeout(8000);
  await p.addInitScript({ path: "node_modules/axe-core/axe.min.js" });
  const page = await p.goto(url);
  expect(page.headers()["content-security-policy"]).toBeTruthy();
  const nav = p.locator("nav");
  await expect(nav).toBeVisible();
  const issues = [];
  async function scan(name) {
    await p.evaluate(() => document.fonts.ready);
    const findings = await p.evaluate(async () =>
      (
        await window.axe.run({
          runOnly: ["wcag2a", "wcag2aa", "wcag21a", "wcag21aa", "wcag22aa"],
        })
      ).violations.map((v) => ({
        rule: v.id,
        count: v.nodes.length,
        selector: v.nodes[0].target,
      })),
    );
    for (const f of findings) issues.push({ name, ...f });
  }
  await scan("dashboard");
  await p.keyboard.press("Tab");
  await expect(p.getByText("Skip to content")).toBeFocused();
  await p.keyboard.press("Enter");
  const content = p.locator("#workspace-content");
  await expect(content).toBeFocused();
  for (const name of [
    "Employees",
    "Reports",
    "Integrations",
    "Drafts",
    "Dashboard",
  ]) {
    await nav.getByTitle(name, { exact: true }).click();
    await expect(content).toBeFocused();
    await expect(content).toHaveAttribute("aria-label", name);
    if (name === "Integrations")
      await expect(p.getByText("Disabled", { exact: true })).toBeVisible();
    await scan(name);
  }
  await p.setViewportSize({ width: 768, height: 1024 });
  await p.getByLabel("Dark mode").click();
  await scan("dark tablet");
  await p.setViewportSize({ width: 390, height: 844 });
  const toggle = p.getByLabel("Toggle navigation");
  await toggle.focus();
  await p.keyboard.press("Enter");
  await expect(nav.locator('[aria-current="page"]')).toBeFocused();
  await scan("mobile navigation");
  await p.keyboard.press("Escape");
  await expect(toggle).toBeFocused();
  await expect(toggle).toHaveAttribute("aria-expanded", "false");
  await expect(nav).toBeHidden();
  await scan("dark mobile");
  const privateEntries = await p.evaluate(async () => {
    const entries = await Promise.all(
      (await caches.keys()).map(
        async (k) =>
          (await (await caches.open(k)).keys()).filter((r) =>
            new URL(r.url).pathname.startsWith("/api/"),
          ).length,
      ),
    );
    return entries.reduce((n, x) => n + x, 0);
  });
  expect(privateEntries).toBe(0);
  console.log(JSON.stringify(issues));
  expect(issues.length).toBe(0);
} finally {
  await browser.close();
}
