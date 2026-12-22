import { chromium, expect } from "@playwright/test";
import { randomUUID } from "node:crypto";
const url = process.env.OPERATIONS_TEST_URL;
if (url !== "http://127.0.0.1:18093/")
  throw Error("Use the isolated operations demo");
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
      /Saved|Completed|Answer incorrect/,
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
  const details = async (p, name) =>
    p
      .locator("summary")
      .filter({ hasText: new RegExp("^" + name + "$") })
      .first()
      .click();
  const choose = async (p, k) => field(p, k).first().selectOption({ index: 1 });
  const mobile = async () =>
    expect(await learner.evaluate(() => document.body.scrollWidth)).toBe(390);
  await visit(admin, "Expenses");
  await click(admin, "Categories");
  await fill(admin, { name: "Travel " + tag, limitAmount: "250" });
  await sent(admin, "Add category");
  await visit(learner, "Expenses");
  await click(learner, "New claim");
  await choose(learner, "category");
  await fill(learner, { amount: "120", purpose: title, center: "HQ" });
  await sent(learner, "Submit claim");
  await mobile();
  await visit(manager, "Expenses");
  await details(manager, "First review");
  await fill(manager, { amount: "100" });
  await sent(manager, "Save decision");
  await click(admin, "Claims");
  await click(admin, "Refresh");
  await details(admin, "Finance review");
  await sent(admin, "Save decision");
  await details(admin, "Record reimbursement");
  await fill(admin, { amount: "50", reference: tag, previewMonth: "2035-05" });
  await sent(admin, "Record payment");
  await expect(admin.getByText("Partial", { exact: true })).toBeVisible();
  await expect(admin.getByText(/Payroll preview 2035-05/)).toBeVisible();
  await click(admin, "Summary");
  await expect(admin.getByText(/Paid 50.00/)).toBeVisible();
  await visit(admin, "Project time");
  await click(admin, "Projects");
  await details(admin, "New client");
  await fill(admin, { name: "Client " + tag });
  await sent(admin, "Add client");
  await details(admin, "New project");
  const form = (label) =>
    admin.locator("form").filter({ hasText: label }).first();
  await choose(admin, "client");
  await field(form("Create project"), "name").fill(course);
  await fill(admin, { hourly: "80" });
  await sent(admin, "Create project");
  await details(admin, "Assign team member");
  await choose(admin, "project");
  await field(admin, "employee").selectOption(student);
  await sent(admin, "Assign member");
  await details(admin, "New task");
  await choose(form("Create task"), "project");
  await field(form("Create task"), "name").fill("Support");
  await sent(admin, "Create task");
  await visit(learner, "Project time");
  await click(learner, "Log time");
  await choose(learner, "task");
  await fill(learner, { minutes: "45", description: "Review requests" });
  await sent(learner, "Save draft");
  await sent(learner, "Submit time");
  await mobile();
  await visit(manager, "Project time");
  await sent(manager, "Approve time");
  await click(learner, "Refresh");
  await expect(
    learner.locator("section b").filter({ hasText: "Approved" }),
  ).toBeVisible();
  await expect(learner.getByText("Correct entry")).toHaveCount(0);
  await click(admin.locator("article"), "Reports");
  await click(admin, "Refresh");
  await expect(admin.getByText(/60.00 cost/).first()).toBeVisible();
  await visit(admin, "Assets");
  await click(admin, "Register");
  await fill(admin, {
    name: "Computer",
    tag,
    category: "Laptop",
    condition: "New",
  });
  await sent(admin, "Register asset");
  await details(admin, "Update asset");
  await field(admin, "employee").selectOption(student);
  await fill(admin, { condition: "Good" });
  await sent(admin, "Save update");
  await visit(learner, "Assets");
  await details(learner, "Update asset");
  await sent(learner, "Save update");
  await expect(learner.getByText(/Acknowledged/)).toBeVisible();
  await mobile();
  await details(learner, "Update asset");
  await field(learner, "action").selectOption("Damaged");
  await fill(learner, { condition: "Cracked display" });
  await sent(learner, "Save update");
  await click(admin, "Refresh");
  await expect(admin.getByText("Damaged", { exact: true })).toBeVisible();
  for (const action of ["Maintain", "Restore"]) {
    await details(admin, "Update asset");
    await field(admin, "action").selectOption(action);
    await fill(admin, { condition: "Display service" });
    await sent(admin, "Save update");
  }
  await expect(admin.getByText("Available", { exact: true })).toBeVisible();
  expect(errors).toEqual([]);
  console.log(
    "Expense review, partial payment, project time, approval, cost and equipment acknowledgement passed",
  );
} finally {
  await browser.close();
}
