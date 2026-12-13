// Final screenshots of every screen, in api mode, against the demo-profile backend, into ../screenshots/final/.
// One fixed window size (1440 x 900, the visible window, not the full page) so the images are comparable.
// Run it with `scripts/client-e2e.sh capture`, ideally after the e2e test so that the screens have more than the seed data.
// Each person signs in once and reaches every screen by clicking (the session token lives in memory only).
import { mkdir, readdir, rm } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import path from "node:path";
import { chromium } from "playwright";

const here = path.dirname(fileURLToPath(import.meta.url));
const baseUrl = process.env.BASE_URL ?? "http://localhost:3000";
const apiUrl = process.env.API_URL ?? "http://localhost:8080";
const demoPassword = process.env.DEMO_PASSWORD;
if (!demoPassword) throw new Error("DEMO_PASSWORD is required");

const outDir = path.resolve(here, "..", "screenshots", "final");
await mkdir(outDir, { recursive: true });
for (const file of await readdir(outDir)) if (file.endsWith(".png")) await rm(path.join(outDir, file));

const VIEWPORT = { width: 1440, height: 900 };
const browser = await chromium.launch();
const problems = [];
let step = 0;

async function open(username, password = demoPassword, { dashboard = true } = {}) {
  const context = await browser.newContext({ viewport: VIEWPORT, colorScheme: "light" });
  await context.addInitScript(() => { try { window.localStorage.setItem("juryflow.theme", "light"); window.localStorage.setItem("juryflow.tour.disabled", "1"); } catch { /* storage blocked */ } }); // the first-run tour would cover the screens
  const page = await context.newPage();
  page.on("pageerror", (error) => problems.push(`${username}: page error: ${error.message}`));
  await page.goto(`${baseUrl}/login/`, { waitUntil: "networkidle" });
  return { page, signIn: async () => {
    await page.getByLabel("Username").fill(username);
    await page.getByLabel("Password").fill(password);
    await page.getByRole("button", { name: "Sign in" }).click();
    if (dashboard) await page.getByRole("heading", { level: 1, name: /dashboard/i }).waitFor({ timeout: 20000 });
  } };
}

async function shoot(page, name) {
  step += 1;
  await page.waitForTimeout(400); // let charts and tables settle
  const file = path.join(outDir, `${String(step).padStart(2, "0")}-${name}.png`);
  await page.screenshot({ path: file });
  console.log(`saved ${path.relative(process.cwd(), file)}`);
}

const nav = (page, name) => page.getByRole("navigation", { name: "Main" }).getByRole("link", { name, exact: true }).click();
const screen = async (page, link, title, name, settle) => {
  await nav(page, link);
  await page.getByRole("heading", { level: 1, name: title }).waitFor({ timeout: 20000 });
  if (settle) await settle(page);
  await page.getByText("Loading", { exact: false }).first().waitFor({ state: "hidden", timeout: 5000 }).catch(() => undefined);
  await shoot(page, name);
};

async function api(method, route, token, body) {
  const response = await fetch(`${apiUrl}${route}`, { method, headers: { "Content-Type": "application/json", ...(token ? { Authorization: `Bearer ${token}` } : {}) }, body: body === undefined ? undefined : JSON.stringify(body) });
  const text = await response.text();
  return { status: response.status, body: text ? JSON.parse(text) : null };
}

try {
  // Login screen, and the screen of a student who must change the password.
  const anonymous = await open("nobody");
  await shoot(anonymous.page, "login");
  await anonymous.page.close();

  const token = (await api("POST", "/api/auth/login", null, { username: "marta", password: demoPassword })).body.token;
  const suffix = Date.now().toString(36).slice(-5);
  const forcedUser = `forced.${suffix}`;
  const forcedPassword = `Temp-${demoPassword.slice(0, 8)}-1`;
  await api("POST", "/api/users/students", token, { username: forcedUser, password: forcedPassword, fullName: `New Student ${suffix}`, email: `${forcedUser}@students.example`, studentNumber: `F${suffix}` });
  const forced = await open(forcedUser, forcedPassword, { dashboard: false });
  await forced.signIn();
  await forced.page.getByRole("heading", { level: 1, name: "Choose a new password" }).waitFor({ timeout: 20000 });
  await shoot(forced.page, "forced-password-change");
  await forced.page.close();

  // Student with a project in progress (demo "ana"): dashboard, project, deliverable, account.
  const ana = await open("ana"); await ana.signIn();
  await shoot(ana.page, "student-dashboard");
  await screen(ana.page, "Project", "Project detail", "project-detail");
  await screen(ana.page, "Submit deliverable", "Submit deliverable", "deliverable-submission");
  await ana.page.getByRole("link", { name: "Change password" }).click();
  await ana.page.getByRole("heading", { level: 1, name: "My account" }).waitFor();
  await shoot(ana.page, "account");
  await ana.page.close();

  // Student without a project (demo "hugo"): the proposal form.
  const hugo = await open("hugo"); await hugo.signIn();
  await screen(hugo.page, "Proposal", "Project proposal", "proposal-form");
  await hugo.page.close();

  // Supervisor (demo "carlos").
  const carlos = await open("carlos"); await carlos.signIn();
  await shoot(carlos.page, "professor-dashboard");
  await screen(carlos.page, "Proposal review", "Proposal review", "proposal-review");
  await screen(carlos.page, "Deliverable review", "Deliverable review", "deliverable-review");
  await screen(carlos.page, "Scheduling and jury", "Defence scheduling and jury", "defence-scheduling");
  await screen(carlos.page, "Edition comparison", "Edition comparison", "edition-comparison-professor");
  await carlos.page.close();

  // Administrator and jury member (demo "marta"): the defence screens (with the data of the e2e project), administration.
  const marta = await open("marta"); await marta.signIn();
  await screen(marta.page, "Session record", "Defence session record", "defence-session");
  await screen(marta.page, "Grading sheet", "Jury grading sheet", "grading-sheet");
  await screen(marta.page, "Minutes", "Jury minutes preview", "minutes");
  await screen(marta.page, "Editions", "Edition administration", "edition-admin");
  await screen(marta.page, "Students", "Students administration", "students-admin");
  await screen(marta.page, "Edition comparison", "Edition comparison", "edition-comparison-admin");
  await screen(marta.page, "Professors", "Professors", "professors-admin");
  await screen(marta.page, "Login activity", "Login activity", "login-activity");
  // A project in progress, opened from the administrator's dashboard card: the supervisor can be reassigned here.
  await nav(marta.page, "Dashboard");
  await marta.page.getByRole("heading", { level: 1, name: /dashboard/i }).waitFor();
  await marta.page.getByRole("heading", { name: /Projects in progress/ }).locator("xpath=ancestor::section[1]").getByRole("link", { name: "Open" }).first().click();
  await marta.page.getByRole("heading", { level: 1, name: "Project detail" }).waitFor({ timeout: 20000 });
  await marta.page.getByRole("heading", { name: "Supervisor", exact: true }).waitFor({ timeout: 20000 });
  await shoot(marta.page, "project-detail-admin-supervisor");
  await marta.page.close();
} catch (error) {
  problems.push(`the capture stopped: ${error.message}`);
} finally {
  await browser.close();
}

if (problems.length > 0) {
  console.error(`\ncapture problems:\n${problems.join("\n")}`);
  process.exit(1);
}
console.log(`\n${step} screenshots (${VIEWPORT.width}x${VIEWPORT.height}) in ${outDir}`);
