import { chromium, expect } from "@playwright/test";
import { randomUUID } from "node:crypto";
const url = process.env.SUBSCRIPTION_TEST_URL;
if (url !== "http://127.0.0.1:18097/")
  throw Error("Use the isolated subscription demo");
const browser = await chromium.launch({ channel: "chrome" });
try {
  const admin = await browser.newPage(),
    learner = await browser.newPage({ viewport: { width: 390, height: 844 } }),
    manager = await browser.newPage();
  const errors = [];
  for (const p of [admin, learner, manager]) {
    p.on("pageerror", (e) => errors.push(e.message));
    p.setDefaultTimeout(12000);
  }
  const tag = randomUUID().slice(0, 6),
    title = "Review " + tag,
    course = "Orientation " + tag;
  const click = (p, name) =>
    p.getByRole("button", { name, exact: true }).click();
  const visit = async (p, name) => {
    if (p === learner) await click(p, "Toggle navigation");
    await p.locator("nav").getByTitle(name, { exact: true }).click();
    await expect(p.locator(".development .tabs")).toBeVisible();
  };
  const field = (p, k) => p.locator('[name="' + k + '"]');
  const fill = async (p, fields) => {
    for (const [k, v] of Object.entries(fields)) await field(p, k).fill(v);
  };
  const sent = async (p, name) => {
    const response = p.waitForResponse(
      (r) => r.request().method() === "POST" && r.url().includes("/api/v1/"),
    );
    await click(p, name);
    const result = await response;
    expect(result.status(), name).toBe(200);
    await expect(p.locator(".development [role=status]")).toHaveText(
      /Saved|active employees/,
    );
  };
  await admin.goto(url);
  await expect(admin.locator("nav")).toBeVisible();
  const csrf = (await (await admin.request.get(url + "api/v1/session")).json())
    .csrf;
  const emails = [];
  for (const [p, role] of [
    [learner, "EMPLOYEE"],
    [manager, "MANAGER"],
  ]) {
    const email = randomUUID() + "@example.test",
      password = randomUUID();
    emails.push(email);
    const created = await admin.request.post(url + "api/v1/employees", {
      headers: { "X-CSRF-TOKEN": csrf },
      data: {
        name: role + " " + tag,
        department: "People",
        email,
        password,
        access_role: role,
        joined: "2025-01-01",
        title: "Staff",
      },
    });
    expect(created.status()).toBe(200);
    await p.addInitScript(() => (sessionStorage.signedOut = "1"));
    await p.goto(url);
    await fill(p, { username: email, password });
    await click(p, "Sign in");
  }
  await admin.reload();
  const workspace = await (
    await admin.request.get(url + "api/v1/workspace")
  ).json();
  const [student, lead] = emails.map((email) =>
    String(workspace.employees.find((e) => e.email === email).id),
  );
  const details = (p, name) =>
    p
      .locator("summary")
      .filter({ hasText: new RegExp("^" + name + "$") })
      .click();
  await visit(admin, "Subscription");
  await details(admin, "Review activation");
  await sent(admin, "Start sandbox trial");
  await expect(admin.getByText("Trial", { exact: true })).toBeVisible();
  await expect(
    admin.getByText("Current usage exceeds this plan’s limits."),
  ).toBeVisible();
  await expect(
    admin.getByRole("button", { name: "Create Core invoice" }),
  ).toHaveCount(0);
  await sent(admin, "Create Plus invoice");
  await sent(admin, "Simulate payment");
  await expect(admin.getByText("Paid", { exact: true })).toBeVisible();
  await click(admin, "Overview");
  await sent(admin, "Disable daily reports");
  await expect(
    admin.getByText(/Daily report delivery is unavailable/),
  ).toBeVisible();
  await sent(admin, "Create Plus invoice");
  await sent(admin, "Simulate payment");
  await expect(admin.getByText("Paid", { exact: true })).toHaveCount(2);
  await click(admin, "Support");
  await details(admin, "New support request");
  await field(admin, "recipient").selectOption(student);
  await fill(admin, { subject: title, purpose: "Verify plan capacity" });
  await sent(admin, "Grant access");
  await visit(learner, "Subscription");
  await expect(learner.getByText("Billing", { exact: true })).toHaveCount(0);
  await sent(learner, "View usage");
  await expect(learner.locator(".subscription [role=status]")).toContainText(
    "document versions",
  );
  expect(await learner.evaluate(() => document.body.scrollWidth)).toBe(390);
  await visit(manager, "Subscription");
  await expect(
    manager.getByText("No support requests available."),
  ).toBeVisible();
  await click(admin, "Refresh");
  await expect(admin.getByText(/1 usage views/)).toBeVisible();
  await sent(admin, "Revoke access");
  await click(learner, "Refresh");
  await expect(
    learner.getByText("No support requests available."),
  ).toBeVisible();
  const billing = url + "api/v1/subscription";
  const headers = { "X-CSRF-TOKEN": csrf };
  const invoice = randomUUID();
  const issued = await admin.request.post(billing + "/invoices", {
    headers,
    data: { id: invoice, tier: "Plus" },
  });
  expect(issued.status()).toBe(200);
  const state = await (await admin.request.get(billing)).json();
  const { amount, currency } = state.invoices.find((i) => i.id === invoice);
  const event = { eventId: randomUUID(), amount, currency };
  const pay = () =>
    admin.request.post(billing + "/invoices/" + invoice + "/payments", {
      headers,
      data: event,
    });
  const results = await Promise.all([pay(), pay()]);
  expect(results.map((r) => r.status())).toEqual([200, 200]);
  const final = await (await admin.request.get(billing)).json();
  expect(final.plan.revision).toBe(state.plan.revision + 1);
  expect(
    final.invoices.filter((i) => i.event_id === event.eventId),
  ).toHaveLength(1);
  expect(errors).toEqual([]);
  console.log(
    "Trial, seat-based renewals, concurrent duplicate events, payments, scoped usage, revocation and mobile checks passed",
  );
} finally {
  await browser.close();
}
