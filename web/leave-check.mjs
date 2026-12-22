import { chromium, expect } from "@playwright/test";
import { randomUUID } from "node:crypto";
const url = process.env.LEAVE_TEST_URL;
if (url !== "http://127.0.0.1:18090/")
  throw Error("Use a disposable leave demo");
const browser = await chromium.launch({ channel: "chrome" });
try {
  const admin = await browser.newPage({
    viewport: { width: 1440, height: 960 },
  });
  const member = await browser.newPage({
    viewport: { width: 390, height: 850 },
  });
  const errors = [];
  for (const page of [admin, member]) {
    page.on("pageerror", (e) => errors.push(e.message));
    page.setDefaultTimeout(12000);
  }
  const click = (p, name) =>
    p.getByRole("button", { name, exact: true }).click();
  const visit = async (p) => {
    if (p === member) await click(p, "Toggle navigation");
    await p
      .locator("nav")
      .getByTitle("Leave requests", { exact: true })
      .click();
    await expect(p.locator(".leaveCards")).toBeVisible();
  };
  const email = randomUUID() + "@example.test",
    password = randomUUID(),
    name = "River " + email.slice(0, 6);
  await admin.goto(url);
  await visit(admin);
  const csrf = (await (await admin.request.get(url + "api/v1/session")).json())
    .csrf;
  const created = await admin.request.post(url + "api/v1/employees", {
    headers: { "X-CSRF-TOKEN": csrf },
    data: {
      name,
      department: "People",
      email,
      password,
      access_role: "EMPLOYEE",
      joined: "2025-01-01",
      title: "Associate",
    },
  });
  expect(created.ok()).toBeTruthy();
  await click(admin, "Policies");
  await click(admin, "New policy");
  const form = admin.getByRole("dialog");
  const kind =
    "Flex " +
    randomUUID()
      .replace(/[^a-z]/g, "")
      .slice(0, 7);
  await form.locator("[name=kind]").fill(kind);
  await form.locator("[name=allowance]").fill("3");
  await click(form, "Publish policy");
  await expect(form).toBeHidden();
  await expect(admin.locator(".leaveAccount")).toContainText(kind);
  await member.addInitScript(() => (sessionStorage.signedOut = "1"));
  await member.goto(url);
  await member.locator("[name=username]").fill(email);
  await member.locator("[name=password]").fill(password);
  await click(member, "Sign in");
  await visit(member);
  const day = new Date(Date.now() + 4 * 86400000);
  while ([0, 6].includes(day.getUTCDay())) day.setUTCDate(day.getUTCDate() + 1);
  await click(member, "Request leave");
  const modal = member.getByRole("dialog");
  await modal.locator("[name=kind]").selectOption({ label: kind });
  await modal.locator("[name=hours]").selectOption("4");
  await modal.locator("[name=starts]").fill(day.toISOString().slice(0, 10));
  await modal.locator("[name=reason]").fill("Personal");
  await click(modal, "Submit request");
  await expect(modal).toBeHidden();
  await expect(member.locator(".list.leaves")).toContainText("Pending");
  expect(await member.evaluate(() => document.body.scrollWidth)).toBe(390);
  await admin.reload();
  await visit(admin);
  const row = admin.locator("tbody tr").filter({ hasText: name });
  await click(row, "Approve");
  await click(form, "Approve");
  await expect(row).toContainText("Approved");
  await member.reload();
  await visit(member);
  await click(member, "Cancel request");
  await click(modal, "Cancel request");
  await expect(member.locator(".list.leaves")).toContainText("Cancelled");
  await click(member, "Ledger");
  await expect(member.locator(".leaveAccount")).toContainText("Reserved");
  await expect(member.locator(".leaveAccount")).toContainText("Cancelled");
  for (const tab of ["Balances", "Calendar", "Policies"]) {
    await click(member, tab);
    expect(await member.evaluate(() => document.body.scrollWidth), tab).toBe(
      390,
    );
  }
  await expect(member.getByText("New policy")).toHaveCount(0);
  expect(errors).toEqual([]);
  console.log(
    "Policy publication, mobile half-day leave, approval, cancellation and ledger passed",
  );
} finally {
  await browser.close();
}
