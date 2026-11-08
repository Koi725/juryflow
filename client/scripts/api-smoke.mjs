// Drives the client (DATA_SOURCE=api, dev server with the /api proxy) against a real backend:
// login as the admin, create a course and an edition, add milestones and criteria, register a student,
// then dry-run and commit an Excel import. Screenshots of every step go to ../screenshots/api-smoke/.
// Navigation is client-side only (sidebar clicks): the session token lives in memory and a reload would drop it.
import { mkdir, readdir, rm, writeFile } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import path from "node:path";
import os from "node:os";
import { chromium } from "playwright";
import writeXlsxFile from "write-excel-file/node";

const here = path.dirname(fileURLToPath(import.meta.url));
const baseUrl = process.env.BASE_URL ?? "http://localhost:3000";
const adminUsername = process.env.ADMIN_USERNAME;
const adminPassword = process.env.ADMIN_PASSWORD;
if (!adminUsername || !adminPassword) throw new Error("ADMIN_USERNAME and ADMIN_PASSWORD are required");

const outDir = path.resolve(here, "..", "screenshots", "api-smoke");
await mkdir(outDir, { recursive: true });
for (const file of await readdir(outDir)) if (file.endsWith(".png")) await rm(path.join(outDir, file));

const workDir = path.join(os.tmpdir(), `juryflow-smoke-${process.pid}`);
await mkdir(workDir, { recursive: true });

/** A real .xlsx workbook with the columns the server expects. */
async function workbook(name, rows) {
  const file = path.join(workDir, name);
  const data = [["student_number", "full_name", "email", "username"], ...rows].map((row) => row.map((value) => ({ value })));
  await writeFile(file, await writeXlsxFile(data).toBuffer());
  return file;
}
const cleanFile = await workbook("students.xlsx", [
  ["A2001", "Import Student One", "import.one@students.example", "import.one"],
  ["A2002", "Import Student Two", "import.two@students.example", "import.two"],
  ["A2003", "Import Student Three", "import.three@students.example", "import.three"],
]);
const brokenFile = await workbook("students-with-errors.xlsx", [
  ["A2001", "Import Student One", "import.one@students.example", "import.one"],
  ["A2004", "Broken Row", "not-an-email", "broken.row"],
]);

const browser = await chromium.launch();
const context = await browser.newContext({ viewport: { width: 1440, height: 900 } });
await context.addInitScript(() => { try { window.localStorage.setItem("juryflow.tour.disabled", "1"); } catch { /* storage blocked */ } }); // the first-run tour would cover the screens
const page = await context.newPage();
const problems = [];
page.on("pageerror", (error) => problems.push(`page error: ${error.message}`));
page.on("response", (response) => {
  if (response.url().includes("/api/") && response.status() >= 500) problems.push(`${response.status()} ${response.url()}`);
});

let step = 0;
const shoot = async (name) => {
  step += 1;
  const file = path.join(outDir, `${String(step).padStart(2, "0")}-${name}.png`);
  await page.screenshot({ path: file, fullPage: true });
  console.log(`saved ${path.relative(process.cwd(), file)}`);
};
const expectText = (text, timeout = 15000) => page.getByText(text, { exact: false }).first().waitFor({ timeout });
const section = (title) => page.getByRole("heading", { name: title }).locator("xpath=ancestor::section[1]");

// 1. Login against the real server
await page.goto(`${baseUrl}/login/`, { waitUntil: "networkidle" });
await shoot("login-api-mode");
await page.getByLabel("Username").fill(adminUsername);
await page.getByLabel("Password").fill(adminPassword);
await page.getByRole("button", { name: "Sign in" }).click();
await page.getByText("Professor dashboard").first().waitFor();
await shoot("signed-in-admin");

// 2. Course
await page.getByRole("link", { name: "Editions" }).click();
await expectText("Edition administration");
await expectText("There is no course yet");
await shoot("editions-empty-server");
const courseForm = page.locator("fieldset", { hasText: "New course" });
await courseForm.getByLabel(/Code/).fill("PROJ");
await courseForm.getByLabel(/Name/).fill("Project course");
await courseForm.getByRole("button", { name: "Create course" }).click();
await expectText("Course created.");
await shoot("course-created");

// 3. Edition
await page.getByLabel("Course", { exact: true }).selectOption({ label: "Project course" });
await page.getByLabel(/Academic year/).fill("2026/2027");
await page.getByRole("button", { name: "Create edition" }).click();
await expectText("Edition created.");
await expectText("Milestones and deadlines - Project course 2026/2027");
await shoot("edition-created");

// 4. Milestones
const milestone = async (name, deadline, description) => {
  const form = page.locator("fieldset", { hasText: "Add milestone" });
  await form.getByLabel(/^Name/).fill(name);
  await form.getByLabel(/Deadline/).fill(deadline);
  await form.getByLabel("Description").fill(description);
  await form.getByRole("button", { name: "Save milestone" }).click();
  await expectText("Milestone saved.");
};
await milestone("Milestone 1", "2027-03-01T23:59", "Architecture and data model");
await milestone("Final submission", "2027-05-31T23:59", "Report and source code");
await expectText("Architecture and data model");
await shoot("milestones-added");

// 5. Criteria (the whole set in one PUT)
const criteria = section(/Assessment criteria/);
await criteria.getByRole("button", { name: "Add criterion" }).click();
await criteria.getByRole("button", { name: "Add criterion" }).click();
await criteria.getByLabel("Criterion 1").fill("Report quality");
await criteria.getByLabel("Weight (%) 1").fill("60");
await criteria.getByLabel("Criterion 2").fill("Defence");
await criteria.getByLabel("Weight (%) 2").fill("40.5");
await criteria.getByRole("button", { name: "Save criteria" }).click();
await expectText("Weights add up to 100.5");
await shoot("criteria-rejected-total-not-100");
await criteria.getByLabel("Weight (%) 2").fill("40");
await criteria.getByRole("button", { name: "Save criteria" }).click();
await expectText("Criteria saved.");
await shoot("criteria-saved");

// 6. Register a student
await page.getByRole("link", { name: "Students" }).click();
await expectText("Students administration");
await expectText("Enrolled in this edition");
await page.getByLabel(/Student number/).fill("A1001");
await page.getByLabel(/Full name/).fill("Smoke Student");
await page.getByLabel(/^Email/).fill("smoke.student@students.example");
await page.getByLabel(/^Username/).fill("smoke.student");
await page.getByLabel(/Initial password/).fill(`${adminPassword}-student`);
await page.getByRole("button", { name: "Register student" }).click();
await expectText("Smoke Student was registered.");
await shoot("student-registered");

// 7. Enrol the registered student in the edition
await page.getByLabel("Enrol a student").selectOption({ label: "A1001 - Smoke Student" });
await page.getByRole("button", { name: "Enrol", exact: true }).click();
await expectText("Smoke Student was enrolled.");
await shoot("student-enrolled");

// 8. Import: a file with an error row is checked first and cannot be committed
await page.locator('input[type="file"]').setInputFiles(brokenFile);
await expectText("email is not a valid address");
await shoot("import-dry-run-with-errors");
if (!(await page.getByRole("button", { name: "Import students" }).isDisabled())) problems.push("commit is enabled although a row has errors");

// 9. Import: a clean file, dry run then commit
await page.locator('input[type="file"]').setInputFiles(cleanFile);
await expectText("3 rows: 3 new accounts");
await shoot("import-dry-run-clean");
await page.getByRole("button", { name: "Import students" }).click();
await expectText("Import complete: 3 accounts created");
await expectText("shown only once");
await shoot("import-committed-one-time-passwords");

// 10. The new accounts exist and are enrolled
await page.getByLabel("Search").fill("import.");
await expectText("Import Student Three");
await shoot("students-after-import");

await browser.close();
await rm(workDir, { recursive: true, force: true });
if (problems.length > 0) {
  console.error(`problems:\n${problems.join("\n")}`);
  process.exit(1);
}
console.log(`api smoke test passed, ${step} screenshots in ${outDir}`);
