import { chromium, expect } from "@playwright/test";
import { randomUUID } from "node:crypto";
const url = process.env.DEVELOPMENT_TEST_URL;
if (url !== "http://127.0.0.1:18092/")
  throw Error("Use the isolated development demo");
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
  const due = new Date(Date.now() + 7 * 86400000).toISOString().slice(0, 10);
  await visit(admin, "Performance");
  await click(admin, "Cycles");
  await admin.getByText("New review cycle").click();
  await fill(admin, { title, ends: due });
  await sent(admin, "Create cycle");
  const cycle = admin
    .locator(".development section")
    .filter({ hasText: title });
  await cycle.getByText("Assign reviewers").click();
  await field(cycle, "employee").selectOption(student);
  await field(cycle, "lead").selectOption(lead);
  await click(cycle, "Assign review");
  await expect(cycle).toContainText("1 assigned");
  await visit(learner, "Performance");
  await learner.getByText("Add objective").click();
  await fill(learner, { objective: "Team milestones", target: "4" });
  await sent(learner, "Save objective");
  for (const [p, role, rating] of [
    [learner, "Self", "4"],
    [manager, "Manager", "5"],
  ]) {
    if (p === manager) await visit(p, "Performance");
    await p.getByText(role + " assessment", { exact: true }).click();
    await fill(p, { rating, remarks: role + " comments" });
    await sent(p, "Submit assessment");
    await expect(p.locator(".development")).toContainText(role + " comments");
  }
  await cycle.getByText("Close cycle").click();
  await cycle.getByRole("checkbox").check();
  await sent(admin, "Confirm closure");
  await click(admin, "Appraisals");
  const appraisal = admin
    .locator(".development section")
    .filter({ hasText: title });
  await appraisal.getByText("Review and publish").click();
  await field(appraisal, "summary").fill("Excellent collaboration");
  await sent(admin, "Publish result");
  await click(learner, "Refresh");
  await click(learner, "History");
  await expect(learner.locator(".development")).toContainText(
    "Final score 4.8",
  );
  await expect(learner.locator(".development")).not.toContainText(
    "Manager comments",
  );
  expect(await learner.evaluate(() => document.body.scrollWidth)).toBe(390);
  await visit(admin, "Learning");
  await click(admin, "Courses");
  await admin.getByText("Publish course", { exact: true }).click();
  await fill(admin, {
    title: course,
    category: "Handbook",
    skill: "Writing",
    lesson: "Read the handbook.",
    question: "What did you read?",
    solution: "Handbook",
  });
  await sent(admin, "Publish version");
  const card = admin
    .locator(".development section")
    .filter({ hasText: course });
  await card.getByText("Assign training").click();
  await field(card, "learners").selectOption([student]);
  await field(card, "due").fill(due);
  await field(card, "mandatory").check();
  await sent(admin, "Assign course");
  await visit(learner, "Learning");
  await click(learner, "Start lesson");
  await field(learner, "answer").fill("book");
  await sent(learner, "Submit answer");
  await expect(learner.locator(".development")).toContainText(
    "Answer incorrect",
  );
  await field(learner, "answer").fill("Handbook");
  await sent(learner, "Submit answer");
  await click(learner, "View certificate");
  await expect(learner.getByRole("dialog")).toContainText(course);
  await learner.keyboard.press("Escape");
  await learner.getByText("Rate training").click();
  await field(learner, "feedback").fill("Useful course");
  await sent(learner, "Submit feedback");
  for (const tab of ["Calendar", "Skills", "My training"]) {
    await click(learner, tab);
    expect(await learner.evaluate(() => document.body.scrollWidth)).toBe(390);
  }
  expect(errors).toEqual([]);
  console.log(
    "Three-role reviews, mobile learning, certificate and feedback passed",
  );
} finally {
  await browser.close();
}
