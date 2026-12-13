// End-to-end test of the whole project lifecycle against the real backend (demo profile), in api mode, in a real browser.
// Run it with scripts/client-e2e.sh. Every actor has its own browser context because the session token lives in memory only
// (a reload would drop it), and every screen is reached by clicking, like a person would.
//
//   admin registers + enrols two students -> a student signs in and is forced to change the password
//   -> student proposes -> professor evaluates + approves with a supervisor -> student submits an intermediate deliverable
//   -> supervisor comments + acknowledges -> student submits the final deliverable -> supervisor schedules the defence (3 jury)
//   -> jury records and closes the session -> all 3 jury members grade (the edition's criteria lock) -> minutes PDF is downloaded
//   and checked -> project closed -> the student sees their final grade -> the edition comparison screen shows the edition.
// Also: the admin reassigns the supervisor (and the server refuses it once the defence is scheduled), the student's grade is
// refused before closing, and the admin creates a professor, grants and revokes admin, edits and deletes an edition and reads
// the login activity. The connection indicator is checked too.
import { execFileSync } from "node:child_process";
import { mkdir, readFile, readdir, rm, writeFile } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import { deflateRawSync } from "node:zlib";
import path from "node:path";
import os from "node:os";
import { chromium } from "playwright";

const here = path.dirname(fileURLToPath(import.meta.url));
const baseUrl = process.env.BASE_URL ?? "http://localhost:3000";
const apiUrl = process.env.API_URL ?? "http://localhost:8080";
const demoPassword = process.env.DEMO_PASSWORD;
if (!demoPassword) throw new Error("DEMO_PASSWORD is required");

const outDir = path.resolve(here, "..", "screenshots", "e2e");
await mkdir(outDir, { recursive: true });
for (const file of await readdir(outDir)) if (file.endsWith(".png")) await rm(path.join(outDir, file));
const workDir = path.join(os.tmpdir(), `juryflow-e2e-${process.pid}`);
await mkdir(workDir, { recursive: true });

// ---- fixtures ------------------------------------------------------------------------------------------------------

const pdf = (title) => `%PDF-1.4\n% ${title}\n1 0 obj << /Type /Catalog >> endobj\ntrailer << /Root 1 0 R >>\n%%EOF\n`;

function crc32(buffer) {
  let crc = ~0;
  for (const byte of buffer) {
    crc ^= byte;
    for (let bit = 0; bit < 8; bit++) crc = crc & 1 ? (crc >>> 1) ^ 0xedb88320 : crc >>> 1;
  }
  return ~crc >>> 0;
}

/** A real zip archive with one deflated entry. */
function zip(name, content) {
  const data = Buffer.from(content);
  const packed = deflateRawSync(data);
  const fileName = Buffer.from(name);
  const crc = crc32(data);
  const local = Buffer.alloc(30);
  local.writeUInt32LE(0x04034b50, 0); local.writeUInt16LE(20, 4); local.writeUInt16LE(8, 8);
  local.writeUInt32LE(crc, 14); local.writeUInt32LE(packed.length, 18); local.writeUInt32LE(data.length, 22); local.writeUInt16LE(fileName.length, 26);
  const central = Buffer.alloc(46);
  central.writeUInt32LE(0x02014b50, 0); central.writeUInt16LE(20, 4); central.writeUInt16LE(20, 6); central.writeUInt16LE(8, 10);
  central.writeUInt32LE(crc, 16); central.writeUInt32LE(packed.length, 20); central.writeUInt32LE(data.length, 24); central.writeUInt16LE(fileName.length, 28);
  const localPart = Buffer.concat([local, fileName, packed]);
  const centralPart = Buffer.concat([central, fileName]);
  const end = Buffer.alloc(22);
  end.writeUInt32LE(0x06054b50, 0); end.writeUInt16LE(1, 8); end.writeUInt16LE(1, 10);
  end.writeUInt32LE(centralPart.length, 12); end.writeUInt32LE(localPart.length, 16);
  return Buffer.concat([localPart, centralPart, end]);
}

const milestoneFile = path.join(workDir, "milestone-1.pdf");
const finalFile = path.join(workDir, "final-report.zip");
await writeFile(milestoneFile, pdf("milestone 1"));
await writeFile(finalFile, zip("report.txt", "Final report and source code of the e2e project"));

// ---- helpers -------------------------------------------------------------------------------------------------------

const browser = await chromium.launch();
const problems = [];
const sessions = new Map();
let step = 0;

/** A signed-in person: own browser context and page, started on the login screen. */
async function signIn(label, username, password, { expectDashboard = true } = {}) {
  const context = await browser.newContext({ viewport: { width: 1440, height: 900 }, acceptDownloads: true });
  await context.addInitScript(() => { try { window.localStorage.setItem("juryflow.tour.disabled", "1"); } catch { /* storage blocked */ } }); // the first-run tour would cover the screens
  const page = await context.newPage();
  page.on("pageerror", (error) => problems.push(`${label}: page error: ${error.message}`));
  page.on("response", (response) => {
    if (response.url().startsWith(apiUrl) && response.status() >= 500) problems.push(`${label}: ${response.status()} ${response.url()}`);
  });
  await page.goto(`${baseUrl}/login/`, { waitUntil: "networkidle" });
  await page.getByLabel("Username").fill(username);
  await page.getByLabel("Password").fill(password);
  await page.getByRole("button", { name: "Sign in" }).click();
  if (expectDashboard) await page.getByRole("heading", { level: 1, name: /dashboard/i }).waitFor({ timeout: 20000 });
  sessions.set(label, { context, page });
  return page;
}

async function shoot(page, name) {
  step += 1;
  const file = path.join(outDir, `${String(step).padStart(2, "0")}-${name}.png`);
  await page.screenshot({ path: file, fullPage: true });
  console.log(`saved ${path.relative(process.cwd(), file)}`);
}

const see = (page, text, timeout = 20000) => page.getByText(text, { exact: false }).first().waitFor({ timeout });
const nav = async (page, name) => page.getByRole("navigation", { name: "Main" }).getByRole("link", { name, exact: true }).click();
const heading = (page, name) => page.getByRole("heading", { level: 1, name }).waitFor({ timeout: 20000 });
const row = (page, text) => page.locator("tr", { hasText: text }).first();
/** Selects the option whose text matches (selectOption itself only takes exact labels). */
async function pick(select, pattern) {
  await select.waitFor({ timeout: 20000 });
  const labels = await select.locator("option").allTextContents();
  const label = labels.find((text) => pattern.test(text));
  if (!label) throw new Error(`no option matches ${pattern} in [${labels.join(" | ")}]`);
  await select.selectOption({ label });
}
const check = (condition, message) => { if (!condition) problems.push(message); };
const stage = (name) => console.log(`\n== ${name}`);

/** Direct API calls for the checks that need no screen (a person's token, never printed). */
async function api(method, route, { token, body } = {}) {
  const response = await fetch(`${apiUrl}${route}`, {
    method,
    headers: { "Content-Type": "application/json", ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const text = await response.text();
  return { status: response.status, body: text ? JSON.parse(text) : null };
}
const apiLogin = async (username, password = demoPassword) => (await api("POST", "/api/auth/login", { body: { username, password } })).body.token;

const suffix = Date.now().toString(36).slice(-5);
const alice = { username: `alice.${suffix}`, name: `Alice E2E ${suffix}`, number: `E2${suffix}A`, initial: `Init-${demoPassword.slice(0, 8)}-A1`, chosen: `Chosen-${demoPassword.slice(0, 8)}-A2` };
const bob = { username: `bob.${suffix}`, name: `Bob E2E ${suffix}`, number: `E2${suffix}B`, initial: `Init-${demoPassword.slice(0, 8)}-B1` };
// A random slot, so that repeated runs against the same database do not collide on the jury members' agendas.
const defenceDate = `2027-07-${String(1 + Math.floor(Math.random() * 28)).padStart(2, "0")}`;
const defenceTime = `${String(8 + Math.floor(Math.random() * 10)).padStart(2, "0")}:00`;
const theme = `E2E lifecycle project ${suffix}`;
const summary = "A project created by the end-to-end test to prove the whole workflow from the first proposal to the closed minutes.";

try {
  // 1. Admin registers and enrols two students --------------------------------------------------------------------
  stage("admin: register and enrol two students");
  const marta = await signIn("marta", "marta", demoPassword);
  await see(marta, "Server connected");
  await shoot(marta, "admin-dashboard-server-connected");
  const martaToken = await apiLogin("marta");
  const editionsOfMarta = (await api("GET", "/api/editions/mine", { token: martaToken })).body;
  const demoEdition = editionsOfMarta.find((edition) => edition.academicYear === "2026/2027") ?? editionsOfMarta[0];
  const criteriaBefore = (await api("GET", `/api/editions/${demoEdition.id}/criteria`, { token: martaToken })).body;
  console.log(`criteria locked before the lifecycle: ${criteriaBefore.locked}`);
  await nav(marta, "Students");
  await heading(marta, "Students administration");
  await see(marta, "Enrolled in this edition");
  for (const student of [alice, bob]) {
    await marta.getByLabel(/Student number/).fill(student.number);
    await marta.getByLabel(/Full name/).fill(student.name);
    await marta.getByLabel(/^Email/).fill(`${student.username}@students.example`);
    await marta.getByLabel(/^Username/).fill(student.username);
    await marta.getByLabel(/Initial password/).fill(student.initial);
    await marta.getByRole("button", { name: "Register student" }).click();
    await see(marta, `${student.name} was registered.`);
    await marta.getByLabel("Enrol a student").selectOption({ label: `${student.number} - ${student.name}` });
    await marta.getByRole("button", { name: "Enrol", exact: true }).click();
    await see(marta, `${student.name} was enrolled.`);
  }
  await shoot(marta, "admin-students-registered-and-enrolled");

  // 2. The new student is forced to change the password -----------------------------------------------------------
  stage("student: forced password change");
  const aliceBrowser = await signIn("alice", alice.username, alice.initial, { expectDashboard: false });
  await heading(aliceBrowser, "Choose a new password");
  check((await aliceBrowser.getByRole("navigation", { name: "Main" }).count()) === 0, "the forced password screen still shows the navigation");
  await shoot(aliceBrowser, "student-forced-password-change");
  await aliceBrowser.getByLabel(/Current password/).fill(alice.initial);
  await aliceBrowser.getByLabel(/^New password/).fill(alice.chosen);
  await aliceBrowser.getByLabel(/Repeat the new password/).fill(alice.chosen);
  await aliceBrowser.getByRole("button", { name: "Change password" }).click();
  await heading(aliceBrowser, "Student dashboard");
  await shoot(aliceBrowser, "student-dashboard-after-password-change");

  // 3. Student proposes -------------------------------------------------------------------------------------------
  stage("student: proposal");
  await nav(aliceBrowser, "Proposal");
  await heading(aliceBrowser, "Project proposal");
  await aliceBrowser.getByRole("textbox", { name: /^Theme/ }).fill(theme);
  await aliceBrowser.getByLabel(/^Summary/).fill(summary);
  await pick(aliceBrowser.getByLabel("Add a student"), new RegExp(bob.name));
  await aliceBrowser.getByRole("button", { name: "Add member" }).click();
  await shoot(aliceBrowser, "student-proposal-form");
  await aliceBrowser.getByRole("button", { name: "Submit proposal" }).click();
  await heading(aliceBrowser, "Project detail");
  await see(aliceBrowser, theme);
  await shoot(aliceBrowser, "student-proposal-submitted");

  // 4. Professor evaluates and approves ---------------------------------------------------------------------------
  stage("professor: evaluate and approve with a supervisor");
  await nav(marta, "Dashboard");
  await heading(marta, "Professor dashboard");
  await row(marta, theme).getByRole("link", { name: "Review" }).click();
  await heading(marta, "Proposal review");
  await marta.getByRole("button", { name: "Start evaluation" }).click();
  await see(marta, "Evaluation started.");
  await marta.getByRole("radio", { name: /Approve/ }).check();
  await pick(marta.getByLabel(/Supervisor/), /Carlos Mendes/);
  await marta.getByLabel(/^Comment/).fill("Good scope for the semester.");
  await shoot(marta, "professor-proposal-approval");
  await marta.getByRole("button", { name: "Submit decision" }).click();
  await see(marta, "Decision saved.");
  await shoot(marta, "professor-proposal-approved");

  // 4b. The admin reassigns the supervisor (Carlos -> Sofia -> Carlos) ----------------------------------------------------
  stage("admin: reassign the supervisor");
  await nav(marta, "Dashboard");
  await heading(marta, "Professor dashboard");
  await row(marta, theme).getByRole("link", { name: "Open" }).click();
  await heading(marta, "Project detail");
  await marta.getByRole("heading", { name: "Supervisor", exact: true }).waitFor({ timeout: 20000 });
  await shoot(marta, "admin-project-supervisor-card");
  await pick(marta.getByLabel("New supervisor"), /Sofia Lima/);
  await marta.getByRole("button", { name: "Reassign supervisor" }).click();
  await see(marta, "Sofia Lima is now the supervisor.");
  await see(marta, "Supervisor reassigned");
  await shoot(marta, "admin-supervisor-reassigned");
  await pick(marta.getByLabel("New supervisor"), /Carlos Mendes/);
  await marta.getByRole("button", { name: "Reassign supervisor" }).click();
  await see(marta, "Carlos Mendes is now the supervisor.");

  // 5. Student submits the intermediate deliverable ---------------------------------------------------------------
  stage("student: intermediate deliverable");
  await nav(aliceBrowser, "Submit deliverable");
  await heading(aliceBrowser, "Submit deliverable");
  await aliceBrowser.getByLabel("Milestone", { exact: true }).selectOption({ label: "Milestone 1" });
  await aliceBrowser.locator('input[type="file"]').setInputFiles(milestoneFile);
  await aliceBrowser.getByLabel(/Notes/).fill("First version of the architecture.");
  await aliceBrowser.getByRole("button", { name: "Submit deliverable" }).click();
  await see(aliceBrowser, "Deliverable submitted.");
  await shoot(aliceBrowser, "student-intermediate-submitted");

  // 6. Supervisor comments and acknowledges ------------------------------------------------------------------------
  stage("supervisor: review and acknowledge");
  const carlos = await signIn("carlos", "carlos", demoPassword);
  await row(carlos, theme).getByRole("link", { name: "Review Milestone 1" }).click();
  await heading(carlos, "Deliverable review");
  await see(carlos, "milestone-1.pdf");
  await carlos.getByLabel(/Comment/).fill("Looks good, keep the data model up to date.");
  await carlos.getByRole("button", { name: "Send comment" }).click();
  await see(carlos, "Comment sent");
  await shoot(carlos, "supervisor-review-comment");
  await carlos.getByRole("button", { name: "Acknowledge" }).click();
  await see(carlos, "Deliverable acknowledged.");
  await shoot(carlos, "supervisor-acknowledged");

  // 7. Student submits the final deliverable ------------------------------------------------------------------------
  stage("student: final deliverable");
  await nav(aliceBrowser, "Submit deliverable");
  await heading(aliceBrowser, "Submit deliverable");
  await aliceBrowser.getByLabel("Milestone", { exact: true }).selectOption({ label: "Final submission" });
  await see(aliceBrowser, "Final");
  await aliceBrowser.locator('input[type="file"]').setInputFiles(finalFile);
  await aliceBrowser.getByRole("button", { name: "Submit deliverable" }).click();
  await see(aliceBrowser, "Deliverable submitted.");
  await shoot(aliceBrowser, "student-final-submitted");
  await nav(aliceBrowser, "Project");
  await see(aliceBrowser, "Final submitted");
  await see(aliceBrowser, "available after the project is closed");
  await shoot(aliceBrowser, "student-project-final-submitted");
  const aliceToken = await apiLogin(alice.username, alice.chosen);
  const projectsOfAlice = (await api("GET", "/api/projects/mine", { token: aliceToken })).body;
  const projectId = projectsOfAlice.find((candidate) => candidate.theme === theme).id;
  const early = await api("GET", `/api/projects/${projectId}/my-grade`, { token: aliceToken });
  check(early.status === 409 && early.body?.code === "GRADE_NOT_AVAILABLE", `my-grade before closing answered ${early.status} ${early.body?.code}`);
  const outsider = await api("GET", `/api/projects/${projectId}/my-grade`, { token: await apiLogin("carlos") });
  check(outsider.status === 403, `my-grade for a non-member answered ${outsider.status}, expected 403`);

  // 8. Supervisor schedules the defence ------------------------------------------------------------------------------
  stage("supervisor: schedule the defence with 3 jury members");
  await nav(carlos, "Dashboard");
  await heading(carlos, "Professor dashboard");
  await row(carlos, theme).getByRole("link", { name: "Schedule the defence" }).click();
  await heading(carlos, "Defence scheduling and jury");
  await carlos.getByLabel("Date").fill(defenceDate);
  await carlos.getByLabel("Start time").fill(defenceTime);
  await carlos.getByLabel("Room").fill("Room C1");
  await carlos.getByLabel(/Planned duration/).fill("45");
  await pick(carlos.getByLabel("Jury member 1"), /Rui Alves/);
  await pick(carlos.getByLabel("Jury member 2"), /Sofia Lima/);
  await pick(carlos.getByLabel("Jury member 3"), /Marta Costa/);
  await shoot(carlos, "supervisor-defence-form");
  await carlos.getByRole("button", { name: "Save schedule and jury" }).click();
  await see(carlos, "Defence scheduled.");
  await shoot(carlos, "supervisor-defence-scheduled");
  const tooLate = await api("PUT", `/api/projects/${projectId}/supervisor`, { token: martaToken, body: { supervisorId: (await api("GET", "/api/professors", { token: martaToken })).body.find((p) => p.username === "sofia").id } });
  check(tooLate.status === 409 && tooLate.body?.code === "SUPERVISOR_CHANGE_NOT_ALLOWED", `reassigning after the defence was scheduled answered ${tooLate.status} ${tooLate.body?.code}`);

  // 9. Jury records and closes the session ---------------------------------------------------------------------------
  stage("jury: record and close the session");
  const rui = await signIn("rui", "rui", demoPassword);
  await row(rui, theme).getByRole("link", { name: "Open session" }).click();
  await heading(rui, "Defence session record");
  await see(rui, alice.name);
  await shoot(rui, "jury-session-form");
  for (const present of await rui.getByRole("checkbox").all()) if (!(await present.isChecked())) await present.check();
  await rui.getByLabel(new RegExp(`Minutes used by`)).first().fill("20").catch(() => undefined);
  await rui.getByRole("button", { name: "Save record" }).click();
  await see(rui, "Record saved.");
  await rui.getByRole("button", { name: "Close session" }).click();
  await see(rui, "Session closed.");
  await shoot(rui, "jury-session-closed");

  // 10. All three jury members grade ------------------------------------------------------------------------------------
  stage("jury: grading by all three members");
  const sofia = await signIn("sofia", "sofia", demoPassword);
  const grade = async (page, who, base, confirmation) => {
    await nav(page, "Dashboard");
    await heading(page, "Professor dashboard");
    await row(page, theme).getByRole("link", { name: "Grade" }).click();
    await heading(page, "Jury grading sheet");
    const cells = await page.locator('input[type="number"], input[inputmode="decimal"]').all();
    check(cells.length > 0, `${who}: no score inputs on the grading sheet`);
    let value = base;
    for (const cell of cells) {
      await cell.fill(String(value));
      value = value >= 19 ? base : value + 0.5;
    }
    await shoot(page, `grading-${who}-filled`);
    await page.getByRole("button", { name: "Submit my scores" }).click();
    await see(page, confirmation);
    await shoot(page, `grading-${who}-submitted`);
  };
  await grade(rui, "rui", 14, "Your scores were submitted");
  await grade(sofia, "sofia", 15, "Your scores were submitted");
  await grade(marta, "marta", 16, "All jury members submitted");
  await shoot(marta, "grading-complete-all-submitted");

  // 10b. The criteria are locked now that a jury sheet was submitted -------------------------------------------------------
  stage("admin: the criteria are locked");
  const criteriaAfter = (await api("GET", `/api/editions/${demoEdition.id}/criteria`, { token: martaToken })).body;
  check(criteriaAfter.locked === true, "the criteria are not locked after jury sheets were submitted");
  if (criteriaBefore.locked === false) console.log("criteria lock: false before grading, true after");
  const lockedWrite = await api("PUT", `/api/editions/${demoEdition.id}/criteria`, { token: martaToken, body: { criteria: criteriaAfter.criteria } });
  check(lockedWrite.status === 409 && lockedWrite.body?.code === "CRITERIA_LOCKED", `editing locked criteria answered ${lockedWrite.status} ${lockedWrite.body?.code}`);
  await nav(marta, "Editions");
  await heading(marta, "Edition administration");
  await see(marta, "The criteria are locked");
  check(await marta.getByLabel("Criterion 1").isDisabled(), "the criterion name input is not disabled while locked");
  check(await marta.getByRole("button", { name: "Save criteria" }).isDisabled(), "Save criteria is not disabled while locked");
  await shoot(marta, "admin-criteria-locked");

  // 11. Minutes PDF and closing ------------------------------------------------------------------------------------------
  stage("minutes: download the PDF, check it, close the project");
  await nav(marta, "Minutes");
  await heading(marta, "Jury minutes preview");
  await see(marta, "Defence minutes");
  await shoot(marta, "minutes-official");
  const [download] = await Promise.all([
    marta.waitForEvent("download", { timeout: 20000 }),
    marta.getByRole("button", { name: "Download minutes PDF" }).click(),
  ]);
  const pdfPath = path.join(workDir, download.suggestedFilename());
  await download.saveAs(pdfPath);
  const pdfBytes = await readFile(pdfPath);
  console.log(`minutes PDF: ${download.suggestedFilename()}, ${pdfBytes.length} bytes`);
  check(pdfBytes.subarray(0, 5).toString("latin1") === "%PDF-", "the downloaded minutes are not a PDF");
  check(pdfBytes.length > 1000, `the minutes PDF is suspiciously small (${pdfBytes.length} bytes)`);
  check(pdfBytes.toString("latin1").includes("%%EOF"), "the minutes PDF has no end marker");
  check(/minutes/i.test(download.suggestedFilename()), `unexpected PDF name ${download.suggestedFilename()}`);
  // The content, when pdftotext is installed (it is on most Linux CI images and with Homebrew poppler).
  let pdfText = null;
  try {
    pdfText = execFileSync("pdftotext", ["-layout", pdfPath, "-"], { encoding: "utf8" });
  } catch {
    console.log("pdftotext is not installed: the PDF was checked for its header, size and end marker only");
  }
  if (pdfText !== null) {
    for (const expected of [theme, alice.name, bob.name, "Rui Alves", "Sofia Lima", "Marta Costa", "Carlos Mendes", "Final grades", "Room C1"]) {
      check(pdfText.includes(expected), `the minutes PDF does not contain "${expected}"`);
    }
    check(!/DRAFT/.test(pdfText), "the minutes PDF is still marked as a draft after grading");
    console.log("minutes PDF text checked");
  }
  await see(marta, "Minutes PDF saved.");
  await shoot(marta, "minutes-pdf-downloaded");
  await marta.getByRole("button", { name: "Close project" }).click();
  await see(marta, "The project is closed.");
  await shoot(marta, "project-closed");

  // 12. The student sees the closed project -----------------------------------------------------------------------------
  stage("student: sees the closed project");
  await nav(aliceBrowser, "Dashboard"); // leave the page: clicking the link of the page you are on does not reload it
  await heading(aliceBrowser, "Student dashboard");
  await nav(aliceBrowser, "Project");
  await heading(aliceBrowser, "Project detail");
  await aliceBrowser.locator(".badge", { hasText: "Closed" }).first().waitFor({ timeout: 20000 });
  const mine = (await api("GET", `/api/projects/${projectId}/my-grade`, { token: aliceToken }));
  check(mine.status === 200 && typeof mine.body?.finalGrade === "number", `my-grade after closing answered ${mine.status}`);
  await see(aliceBrowser, `${mine.body.finalGrade.toFixed(1)} / ${mine.body.scale}`);
  check(!(await aliceBrowser.getByText("available after the project is closed").count()), "the student still sees the not-yet-available note after closing");
  await shoot(aliceBrowser, "student-project-closed-with-final-grade");

  // 13. Edition comparison (the endpoint belongs to the backend branch that adds it) --------------------------------------
  stage("professor: edition comparison");
  const probe = await api("GET", `/api/courses/${demoEdition.courseId}/editions/comparison`, { token: martaToken });
  if (probe.status === 404 || probe.status === 405) {
    console.log("edition comparison: SKIPPED, this backend has no GET /api/courses/{id}/editions/comparison yet");
  } else {
    check(probe.status === 200, `the comparison endpoint answered ${probe.status}`);
    const ours = probe.body?.find((row) => row.editionId === demoEdition.id);
    check(Boolean(ours), "the comparison has no row for the demo edition");
    check((ours?.projects.total ?? 0) >= 4, `the comparison counts ${ours?.projects.total} projects, expected at least 4`);
    await nav(marta, "Edition comparison");
    await heading(marta, "Edition comparison");
    await marta.getByRole("columnheader", { name: demoEdition.academicYear }).waitFor({ timeout: 20000 });
    check((await marta.getByRole("list", { name: /Projects by state/ }).count()) > 0, "no projects-by-state chart on the comparison screen");
    await shoot(marta, "professor-edition-comparison");
  }

  // 14. Admin housekeeping: professors, edition edit and delete, login activity ---------------------------------------------
  stage("admin: professors, edition edit and delete, login activity");
  const prof = { username: `prof.${suffix}`, name: `Prof E2E ${suffix}` };
  await api("POST", "/api/auth/login", { body: { username: `ghost.${suffix}`, password: "not-a-real-password" } }); // a failed attempt for the audit log
  await nav(marta, "Professors");
  await heading(marta, "Professors");
  await see(marta, "Carlos Mendes");
  check((await marta.getByRole("row", { name: /Marta Costa/ }).getByRole("button").count()) === 0, "an admin is offered to remove their own admin rights");
  await marta.getByLabel(/Full name/).fill(prof.name);
  await marta.getByLabel(/^Email/).fill(`${prof.username}@university.example`);
  await marta.getByLabel(/^Username/).fill(prof.username);
  await marta.getByLabel(/Initial password/).fill(`Init-${demoPassword.slice(0, 8)}-P1`);
  await marta.getByRole("button", { name: "Create professor" }).click();
  await see(marta, `${prof.name} was created.`);
  await shoot(marta, "admin-professor-created");
  await row(marta, prof.name).getByRole("button", { name: "Make administrator" }).click();
  await see(marta, `${prof.name} is now an administrator.`);
  await shoot(marta, "admin-professor-made-admin");
  await row(marta, prof.name).getByRole("button", { name: "Remove administrator" }).click();
  await see(marta, `${prof.name} is no longer an administrator.`);

  const course = (await api("GET", "/api/courses", { token: martaToken })).body[0];
  const extra = await api("POST", `/api/courses/${course.id}/editions`, { token: martaToken, body: { academicYear: "2031/2032" } });
  check(extra.status === 201, `creating the throw-away edition answered ${extra.status}`);
  await nav(marta, "Editions");
  await heading(marta, "Edition administration");
  await see(marta, "2031/2032");
  await row(marta, "2031/2032").getByRole("button", { name: "Edit year" }).click();
  await marta.getByLabel("Academic year", { exact: true }).first().fill("2032/2033");
  await marta.getByRole("button", { name: "Save year" }).click();
  await see(marta, "Academic year changed.");
  await shoot(marta, "admin-edition-year-changed");
  await row(marta, "2032/2033").getByRole("button", { name: "Delete" }).click();
  await see(marta, "This cannot be undone.");
  await shoot(marta, "admin-edition-delete-confirmation");
  await marta.getByRole("button", { name: "Confirm delete" }).click();
  await see(marta, "Edition deleted.");
  await row(marta, demoEdition.academicYear).getByRole("button", { name: "Delete" }).click();
  await marta.getByRole("button", { name: "Confirm delete" }).click();
  await see(marta, "students enrolled or projects, so it cannot be deleted");
  await shoot(marta, "admin-edition-not-empty");

  await nav(marta, "Login activity");
  await heading(marta, "Login activity");
  await see(marta, `ghost.${suffix}`);
  check(await row(marta, `ghost.${suffix}`).getByText("Failed").count() > 0, "the failed attempt is not shown as failed");
  check(await row(marta, "marta").getByText("Signed in").count() > 0, "no successful sign-in of marta in the login activity");
  await shoot(marta, "admin-login-activity");
} catch (error) {
  problems.push(`the test stopped: ${error.message}`);
  for (const [label, { page }] of sessions) {
    step += 1;
    await page.screenshot({ path: path.join(outDir, `zz-failure-${label}.png`), fullPage: true }).catch(() => undefined);
  }
} finally {
  await browser.close();
  await rm(workDir, { recursive: true, force: true });
}

if (problems.length > 0) {
  console.error(`\nE2E FAILED:\n${problems.join("\n")}`);
  process.exit(1);
}
console.log(`\ne2e lifecycle test passed, ${step} screenshots in ${outDir}`);
