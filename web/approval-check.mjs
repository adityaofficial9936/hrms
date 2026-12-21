import { chromium, expect } from "@playwright/test";
import { randomUUID } from "node:crypto";
import { mkdir } from "node:fs/promises";
const url = process.env.WORKFORCE_TEST_URL;
if (!/^http:\/\/127\.0\.0\.1:\d+\/$/.test(url || ""))
  throw Error("Use a disposable local demo");
const browser = await chromium.launch({ channel: "chrome" });
try {
  const admin = await browser.newPage({
    viewport: { width: 1440, height: 960 },
  });
  const member = await browser.newPage({
    viewport: { width: 390, height: 844 },
  });
  const errors = [];
  for (const p of [admin, member]) {
    p.setDefaultTimeout(8000);
    p.on("pageerror", (e) => errors.push(e.message));
  }
  const click = (p, name) =>
    p.getByRole("button", { name, exact: true }).click();
  const open = async (p) => {
    if (p === member) await click(p, "Toggle navigation");
    await p.locator("nav").getByTitle("Approvals").click();
  };
  const email = randomUUID() + "@example.test",
    password = randomUUID();
  await admin.goto(url);
  await open(admin);
  const csrf = (await (await admin.request.get(url + "api/v1/session")).json())
    .csrf;
  const created = await admin.request.post(url + "api/v1/employees", {
    headers: { "X-CSRF-TOKEN": csrf },
    data: {
      name: "Taylor Smith",
      department: "People",
      email,
      password,
      access_role: "EMPLOYEE",
      joined: "2026-01-01",
      title: "Associate",
    },
  });
  expect(created.ok()).toBeTruthy();
  await click(admin, "Workflows");
  await click(admin, "Create workflow");
  const label = "Equipment " + email.slice(0, 5);
  await admin.getByLabel("Workflow name").fill(label);
  await click(admin, "Publish version");
  await expect(admin.getByText(label, { exact: false }).first()).toBeVisible();
  await member.addInitScript(() => (sessionStorage.signedOut = "1"));
  await member.goto(url);
  await member.locator("[name=username]").fill(email);
  await member.locator("[name=password]").fill(password);
  await click(member, "Sign in");
  await open(member);
  await click(member, "New request");
  await member
    .locator("select[name=rule]")
    .selectOption({ label: label + " · INR · v1" });
  const subject = "Monitor " + email.slice(0, 5);
  await member.getByLabel("Subject").fill(subject);
  await member.getByLabel("Amount").fill("15500");
  await click(member, "Submit request");
  await expect(member.getByText(subject)).toBeVisible();
  expect(
    await member.evaluate(() => document.documentElement.scrollWidth),
  ).toBeLessThanOrEqual(390);
  await mkdir("../target/screens", { recursive: true });
  await member.screenshot({ path: "../target/screens/request-mobile.png" });
  await admin.reload();
  await open(admin);
  await expect(admin.getByText(subject)).toBeVisible();
  await admin.screenshot({ path: "../target/screens/approvals.png" });
  await admin
    .locator(".flowItem")
    .filter({ hasText: subject })
    .getByText("Review", { exact: true })
    .click();
  await admin.getByLabel("Comment").fill("Within budget");
  await click(admin, "Save decision");
  await expect(admin.getByText(subject)).toHaveCount(0);
  await click(member, "Workflows");
  await member.locator(".tabs").getByText("Notifications").click();
  await expect(member.getByText("Your request was approved.")).toBeVisible();
  await click(member, "Mark read");
  await expect(member.getByText("Mark read")).toHaveCount(0);
  await click(member, "My requests");
  await click(member, "Details");
  await expect(member.getByText("Within budget")).toBeVisible();
  expect(errors).toEqual([]);
  console.log(
    "Two-session approval, mobile layout, decision history and read status passed",
  );
} finally {
  await browser.close();
}
