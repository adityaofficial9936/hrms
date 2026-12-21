// Run only from SharedTest with disposable fixtures. Read the test mail code via stdin.
import { chromium, expect } from "@playwright/test";
import { createInterface } from "node:readline";
const browser = await chromium.launch({ channel: "chrome" });
try {
  const p = await browser.newPage();
  const errors = [];
  p.on("pageerror", (e) => errors.push(e.message));
  await p.goto(process.argv[2]);
  await p.getByText("Activate account", { exact: true }).click();
  await p.getByLabel("Work email").fill(process.argv[3]);
  await p.getByText("Send verification code").click();
  await expect(p.getByLabel("Verification code")).toBeVisible({
    timeout: 15000,
  });
  const input = createInterface({ input: process.stdin });
  const [code] = await new Promise((resolve) =>
    input.once("line", (line) => resolve([line])),
  );
  input.close();
  await p.getByLabel("Verification code").fill(code);
  await p.getByLabel("New password").fill(crypto.randomUUID());
  await p.getByText("Verify and sign in").click();
  await expect(p.getByText("Welcome back, Alpha!")).toBeVisible({
    timeout: 15000,
  });
  await p.locator("nav").getByTitle("Employees", { exact: true }).click();
  await expect(p.locator("tbody")).not.toContainText("Bravo owner");
  await p.getByLabel("Active company").selectOption({ label: "Bravo" });
  await expect(p.getByText("Welcome back, Bravo!")).toBeVisible({
    timeout: 15000,
  });
  await expect(p.locator("nav").getByTitle("Audit log")).toHaveCount(0);
  await p.reload();
  await expect(p.getByText("Welcome back, Bravo!")).toBeVisible({
    timeout: 15000,
  });
  await p.locator(".account").click();
  await p.getByText("Manage sessions").click();
  await p.getByText("Sign out everywhere").click();
  await expect(p.getByText("Activate account", { exact: true })).toBeVisible();
  expect(errors).toEqual([]);
} finally {
  await browser.close();
}
