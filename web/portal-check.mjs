import { chromium, expect } from "@playwright/test";
import { randomUUID } from "node:crypto";
const url = process.env.PORTAL_TEST_URL;
if (url !== "http://127.0.0.1:18094/")
  throw Error("Use the isolated portal demo");
const browser = await chromium.launch({ channel: "chrome" });
try {
  const admin = await browser.newPage(),
    learner = await browser.newPage({ viewport: { width: 390, height: 844 } }),
    manager = await browser.newPage(),
    hr = await browser.newPage();
  const errors = [];
  for (const p of [admin, learner, manager, hr]) {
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
    await expect(p.locator(".portal .tabs")).toBeVisible();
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
    await expect(p.locator(".portal [role=status]")).toHaveText(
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
    [hr, "HR"],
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
  const [student, lead, officer] = emails.map((email) =>
    String(workspace.employees.find((e) => e.email === email).id),
  );
  const details = (p, name) =>
    p
      .locator("summary")
      .filter({ hasText: new RegExp("^" + name + "$") })
      .click();
  const mobile = async () =>
    expect(await learner.evaluate(() => document.body.scrollWidth)).toBe(390);
  const assign = async (manager_id, revision) => {
    const result = await admin.request.post(
      url + "api/v1/profiles/" + student + "/assignment",
      {
        headers: { "X-CSRF-TOKEN": csrf },
        data: { manager_id, revision, employment_type: "Permanent" },
      },
    );
    expect(result.status()).toBe(200);
  };
  await assign(Number(lead), 0);
  await visit(manager, "My team");
  await expect(
    manager.locator("article").getByText("EMPLOYEE " + tag),
  ).toBeVisible();
  await assign(null, 1);
  await click(manager, "Refresh");
  await expect(
    manager.locator("article").getByText("EMPLOYEE " + tag),
  ).toHaveCount(0);
  await visit(learner, "My workspace");
  await mobile();
  await learner.getByRole("button", { name: "Directory", exact: true }).focus();
  await learner.keyboard.press("Enter");
  await learner.getByPlaceholder("Name, title or department").fill(tag);
  await expect(learner.locator("article").getByText("HR " + tag)).toBeVisible();
  await mobile();
  await visit(learner, "Helpdesk");
  await click(learner, "New request");
  await field(learner, "officer").selectOption(officer);
  await field(learner, "category").selectOption("Grievance");
  await fill(learner, { subject: title, message: "Private report" });
  await sent(learner, "Send request");
  await mobile();
  await visit(admin, "Helpdesk");
  await expect(admin.getByText("No requests yet")).toBeVisible();
  await visit(hr, "Helpdesk");
  await details(hr, "Conversation");
  await expect(hr.getByText("Private report")).toBeVisible();
  await details(hr, "Internal note");
  await hr.getByLabel("Only visible to you").fill("Private HR note");
  await sent(hr, "Save private note");
  await expect(hr.getByText("Private HR note")).toBeVisible();
  await details(hr, "Resolve request");
  await hr.getByLabel("Resolution for reporter").fill("Handled");
  await sent(hr, "Confirm resolution");
  await click(learner, "Refresh");
  await details(learner, "Conversation");
  await expect(learner.getByText("Handled")).toBeVisible();
  await expect(learner.getByText("Private HR note")).toHaveCount(0);
  await field(learner, "rating").selectOption("5");
  await sent(learner, "Send rating");
  await visit(admin, "Community");
  await details(admin, "New announcement");
  await fill(admin, { title: course, body: "Company news" });
  await sent(admin, "Publish");
  await click(admin, "Surveys");
  await details(admin, "New question");
  await fill(admin, { question: "Ready to begin?" });
  await sent(admin, "Publish question");
  await visit(learner, "Community");
  await expect(learner.getByText(course)).toBeVisible();
  await click(learner, "Surveys");
  await field(learner, "choice").selectOption("Positive");
  await sent(learner, "Submit response");
  await expect(learner.getByText("Answered", { exact: true })).toBeVisible();
  await mobile();
  await details(admin, "Close voting");
  await sent(admin, "Confirm closure");
  await expect(
    admin.getByText("Results withheld to protect privacy."),
  ).toBeVisible();
  await click(learner, "Recognition");
  await details(learner, "Recognize a colleague");
  await field(learner, "recipient").selectOption(lead);
  await fill(learner, { title: "Great support", body: "Thanks for your help" });
  await sent(learner, "Publish");
  await expect(learner.getByText("Great support")).toBeVisible();
  await mobile();
  expect(errors).toEqual([]);
  console.log(
    "Four-role portal, team removal, private case, rating, news, recognition, voting and mobile checks passed",
  );
} finally {
  await browser.close();
}
