import { chromium, expect } from "@playwright/test";
import { randomUUID } from "node:crypto";
const url = process.env.LIFECYCLE_TEST_URL;
if (url !== "http://127.0.0.1:18095/")
  throw Error("Use the isolated lifecycle demo");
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
  const details = (p, name) =>
    p
      .locator("summary")
      .filter({ hasText: new RegExp("^" + name + "$") })
      .click();
  const day = (n) =>
    new Date(Date.now() + n * 86400000).toISOString().slice(0, 10);
  const mobile = async () =>
    expect(await learner.evaluate(() => document.body.scrollWidth)).toBe(390);
  await visit(admin, "Benefits");
  await click(admin, "New plan");
  await fill(admin, {
    title,
    monthly: "25",
    closes: day(2),
    starts: day(3),
    ends: day(90),
  });
  await field(admin, "eligibility").selectOption("All");
  await sent(admin, "Publish plan");
  await visit(learner, "Benefits");
  await details(learner, "Select plan");
  await fill(learner, { dependents: "2" });
  await sent(learner, "Confirm enrollment");
  await expect(learner.getByText(/2 dependents/)).toBeVisible();
  await mobile();
  await visit(admin, "Workforce planning");
  await click(admin, "New position");
  await field(admin, "department").selectOption("People");
  await fill(admin, {
    title: "Staff",
    seats: "5",
    budget: "500",
    horizon: day(45),
  });
  await field(admin, "critical").selectOption("Yes");
  await sent(admin, "Save position");
  await details(admin, "Private succession plan");
  await field(admin, "candidate").selectOption(student);
  await field(admin, "readiness").selectOption("Developing");
  await sent(admin, "Add nomination");
  await expect(
    admin.locator("p").filter({ hasText: "Developing" }),
  ).toBeVisible();
  await visit(learner, "Offboarding");
  await click(learner, "Request exit");
  await fill(learner, { lastDay: day(12), reason: "Relocation" });
  await sent(learner, "Submit request");
  await visit(admin, "Offboarding");
  await details(admin, "Review request");
  await fill(admin, { lastDay: day(10) });
  await sent(admin, "Approve and schedule");
  await click(learner, "Refresh");
  await expect(learner.locator("article")).toContainText("Scheduled");
  await learner.getByLabel("Knowledge transfer notes").fill("Completed");
  await sent(learner, "Confirm handover");
  await learner.getByLabel("Exit interview feedback").fill("Thanks");
  await sent(learner, "Submit interview");
  await mobile();
  await click(admin, "Refresh");
  await sent(admin, "Record department clearance");
  await details(admin, "Finance review");
  await fill(admin, { settlement: "350", encashment: "25" });
  await sent(admin, "Record finance clearance");
  await expect(admin.getByText(/Settlement .*350.00/)).toBeVisible();
  expect(errors).toEqual([]);
  console.log(
    "Enrollment, private nomination, exit scheduling, handover, interview, clearance and mobile checks passed",
  );
} finally {
  await browser.close();
}
