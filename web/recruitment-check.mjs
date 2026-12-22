import { chromium, expect } from "@playwright/test";
import { randomUUID } from "node:crypto";
import { mkdir } from "node:fs/promises";
const url = process.env.RECRUITMENT_TEST_URL;
if (!/^http:\/\/127\.0\.0\.1:\d+\/$/.test(url || ""))
  throw Error("Use a disposable local demo");
const browser = await chromium.launch({ channel: "chrome" });
try {
  const hr = await browser.newPage({ viewport: { width: 1440, height: 920 } }),
    app = await browser.newPage({ viewport: { width: 390, height: 844 } });
  const errors = [];
  for (const p of [hr, app]) {
    p.setDefaultTimeout(9000);
    p.on("pageerror", (e) => errors.push(e.message));
  }
  const click = (p, name) =>
    p.getByRole("button", { name, exact: true }).click();
  const nav = (name) =>
    hr.locator("nav").getByTitle(name, { exact: true }).click();
  const unique = randomUUID().slice(0, 6),
    role = "Support engineer " + unique,
    exam = "Product skills " + unique,
    email = unique + "@example.test";
  await mkdir("../target/screens", { recursive: true });
  await hr.goto(url);
  await nav("Job openings");
  await click(hr, "Post a job");
  const modal = hr.getByRole("dialog");
  await modal.getByLabel("Job title").fill(role);
  await modal.getByLabel("Department").selectOption("Engineering");
  await modal.getByLabel("Location").fill("Remote");
  await modal
    .getByLabel("Job description")
    .fill(
      "Help teams resolve customer requests and improve our support tools.",
    );
  await modal.locator("[name=require_pass]").selectOption("true");
  await click(modal, "Save opening");
  await expect(hr.getByText(role, { exact: true })).toBeVisible();
  await nav("Assessments");
  await click(hr, "New assessment");
  await hr.getByLabel("Assessment name").fill(exam);
  await hr.getByLabel("Question text").fill("Which number is even?");
  await hr.getByLabel("Choices").fill("Three\nFour");
  await hr.getByLabel("Correct choice number").fill("2");
  await click(hr, "Add question");
  await hr.locator("select[name=kind1]").selectOption("Written");
  await hr
    .locator("[name=prompt1]")
    .fill("How would you support a new customer?");
  await click(hr, "Publish assessment");
  await expect(hr.getByText(exam, { exact: true })).toBeVisible();
  await app.goto(url + "#careers");
  await app.getByLabel("Search openings").fill(unique);
  await click(app, "Apply");
  await app.getByLabel("Full name").fill("Taylor Brooks");
  await app.getByLabel("Email").fill(email);
  await app
    .locator("[type=file]")
    .setInputFiles({
      name: "resume.txt",
      mimeType: "text/plain",
      buffer: Buffer.from("Two years in product support."),
    });
  await expect(app.getByLabel("Experience and skills")).toHaveValue(
    "Two years in product support.",
  );
  await app.locator("[name=pool_consent]").check();
  await click(app, "Send application");
  const code = await app.getByLabel("Application code").inputValue();
  expect(code.length).toBeGreaterThan(40);
  await click(app, "View application");
  await expect(app.getByText("Applied", { exact: true })).toBeVisible();
  await hr.reload();
  await nav("Candidates");
  await hr.getByPlaceholder("Search candidates").fill(email);
  await click(hr, "Hiring file");
  await hr.locator("[name=kind]").selectOption("Message");
  await hr
    .locator("textarea[name=text]")
    .fill("Please complete the skills assessment.");
  await click(hr, "Post update");
  await expect(
    hr.getByText("Please complete the skills assessment."),
  ).toBeVisible();
  await click(hr, "Tests");
  await hr.locator("select[name=assessment]").selectOption({ label: exam });
  await click(hr, "Invite in portal");
  await expect(hr.getByText(exam + " · Invited")).toBeVisible();
  await app.reload();
  await click(app, "Track application");
  await app.getByLabel("Application code").fill(code);
  await click(app, "View application");
  await expect(
    app.getByText("Please complete the skills assessment."),
  ).toBeVisible();
  await click(app, "Start assessment");
  await app.getByLabel("Four").check();
  await app.locator("textarea").fill("Listen and agree on the next steps.");
  expect(
    await app.evaluate(() => document.documentElement.scrollWidth),
  ).toBeLessThanOrEqual(390);
  await app.screenshot({
    path: "../target/screens/assessment-mobile.png",
    fullPage: true,
  });
  await click(app, "Submit answers");
  await expect(app.getByText("In review", { exact: true })).toBeVisible();
  await click(hr, "Back to list");
  await click(hr, "Hiring file");
  await click(hr, "Tests");
  await hr.getByLabel("Manual points").fill("80");
  await hr.getByLabel("Evaluator feedback").fill("Good response");
  await click(hr, "Finalize score");
  await expect(hr.getByText(/Score 90%/)).toBeVisible();
  await hr.screenshot({ path: "../target/screens/hiring-file.png" });
  await click(app, "Refresh status");
  await expect(app.getByText("90% · Passed")).toBeVisible();
  await nav("Hiring analytics");
  await click(hr, "Talent pool");
  await expect(hr.getByText(role + " · " + email)).toBeVisible();
  await click(app, "Leave talent pool");
  await expect(app.getByText("Leave talent pool")).toHaveCount(0);
  await hr.reload();
  await nav("Hiring analytics");
  await click(hr, "Talent pool");
  await expect(hr.getByText(role + " · " + email)).toHaveCount(0);
  expect(errors).toEqual([]);
  console.log(
    "Public application, private return, recruiter messaging, timed mobile test and manual grading passed",
  );
} finally {
  await browser.close();
}
