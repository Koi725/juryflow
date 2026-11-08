// Saves a full-page PNG of every screen listed on the dev "All screens" page into ../screenshots/,
// plus a few interactive states. Expects a build made with NEXT_PUBLIC_DEV_PAGES=true,
// served at BASE_URL (default http://localhost:4174).
import { mkdir, readdir, rm } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import path from "node:path";
import { chromium } from "playwright";

const here = path.dirname(fileURLToPath(import.meta.url));
const baseUrl = process.env.BASE_URL ?? "http://localhost:4174";
const outDir = path.resolve(here, "..", "screenshots");
const sampleCsv = path.resolve(here, "..", "public", "samples", "students-sample.csv");
const pad = (n) => String(n).padStart(2, "0");

await mkdir(outDir, { recursive: true });
for (const file of await readdir(outDir)) {
  if (file.endsWith(".png")) await rm(path.join(outDir, file));
}

const browser = await chromium.launch();
const context = await browser.newContext({ viewport: { width: 1440, height: 900 } });
await context.addInitScript(() => { try { window.localStorage.setItem("juryflow.tour.disabled", "1"); } catch { /* storage blocked */ } }); // the first-run tour would cover the screens
const page = await context.newPage();
const errors = [];
page.on("pageerror", (error) => errors.push(error.message));

async function open(href) {
  await page.goto(`${baseUrl}${href}`, { waitUntil: "networkidle" });
  await page.waitForSelector("h1, h2", { timeout: 10_000 });
}

async function shoot(name) {
  const file = path.join(outDir, `${name}.png`);
  await page.screenshot({ path: file, fullPage: true });
  console.log(`saved ${path.relative(process.cwd(), file)}`);
}

await open("/dev/screens/");
const screens = await page.$$eval("a[data-screen]", (links) =>
  links.map((link) => ({
    number: Number(link.getAttribute("data-number")),
    slug: link.getAttribute("data-screen"),
    href: link.getAttribute("href"),
  })),
);
await shoot("00-all-screens");

for (const screen of screens) {
  await open(screen.href);
  await page.waitForLoadState("networkidle");
  await shoot(`${pad(screen.number)}-${screen.slug}`);
}

// Interactive states (state is in memory, so each one starts from a fresh load).
await open("/student/proposal/?demo=bruno");
await page.getByRole("button", { name: "Submit proposal" }).click();
await shoot("03b-proposal-form-validation");

await open("/professor/proposal-review/?id=3&demo=carlos");
await page.getByRole("radio", { name: /Approve/ }).check();
await shoot("07b-proposal-review-approve");

await open("/admin/students/?demo=marta");
await page.locator('input[type="file"]').setInputFiles(sampleCsv);
await page.getByText(/Check result/).waitFor();
await shoot("10b-students-admin-import-preview");

await open("/professor/grading/?id=7&demo=carlos");
for (const label of await page.getByRole("spinbutton").all()) await label.fill("12");
await shoot("13b-grading-sheet-live-grades");

await browser.close();
if (errors.length > 0) {
  console.error(`page errors:\n${errors.join("\n")}`);
  process.exit(1);
}
console.log(`screenshots saved to ${outDir}`);
