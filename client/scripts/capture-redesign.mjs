// Saves a 1440 px wide PNG of every screen in the light and the dark theme (mock mode) into ../screenshots/redesign/{light,dark}/,
// plus the guidance layer: guided tour, help panel, command palette, help menu and a toast.
// Expects a build made with NEXT_PUBLIC_DEV_PAGES=true, served at BASE_URL (default http://localhost:3100).
//   NEXT_PUBLIC_DEV_PAGES=true npm run build && npx serve out -l 3100 &
//   node scripts/capture-redesign.mjs
import { mkdir, readdir, rm } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import path from "node:path";
import { chromium } from "playwright";

const here = path.dirname(fileURLToPath(import.meta.url));
const baseUrl = process.env.BASE_URL ?? "http://localhost:3100";
const root = path.resolve(here, "..", "screenshots", "redesign");
const pad = (n) => String(n).padStart(2, "0");
const VIEWPORT = { width: 1440, height: 900 };

const browser = await chromium.launch();
const errors = [];

async function context(theme, { tour = false } = {}) {
  const ctx = await browser.newContext({ viewport: VIEWPORT, colorScheme: theme });
  await ctx.addInitScript(
    ([choice, withTour]) => {
      try {
        window.localStorage.setItem("juryflow.theme", choice);
        if (!withTour) window.localStorage.setItem("juryflow.tour.disabled", "1");
      } catch {
        // storage unavailable: the defaults apply
      }
    },
    [theme, tour],
  );
  const page = await ctx.newPage();
  page.on("pageerror", (error) => errors.push(`${theme}: ${error.message}`));
  return { ctx, page };
}

async function open(page, href, { settle = 1700 } = {}) {
  await page.goto(`${baseUrl}${href}`, { waitUntil: "networkidle" });
  await page.waitForSelector("h1, h2", { timeout: 15_000 });
  await page.waitForTimeout(settle); // the splash fades, the cards and the numbers finish moving
}

async function shoot(page, dir, name, { full = true } = {}) {
  const file = path.join(dir, `${name}.png`);
  await page.screenshot({ path: file, fullPage: full });
  console.log(`saved ${path.relative(process.cwd(), file)}`);
}

for (const theme of ["light", "dark"]) {
  const dir = path.join(root, theme);
  await mkdir(dir, { recursive: true });
  for (const file of await readdir(dir)) if (file.endsWith(".png")) await rm(path.join(dir, file));

  const { ctx, page } = await context(theme);
  await open(page, "/dev/screens/", { settle: 300 });
  const screens = await page.$$eval("a[data-screen]", (links) =>
    links.map((link) => ({ number: Number(link.getAttribute("data-number")), slug: link.getAttribute("data-screen"), href: link.getAttribute("href") })),
  );
  for (const screen of screens) {
    await open(page, screen.href);
    await shoot(page, dir, `${pad(screen.number)}-${screen.slug}`);
  }

  // The guidance layer, on the student dashboard (or the professor one where a professor is needed)
  await open(page, "/student/?demo=ana");
  await page.keyboard.press("Control+K");
  await page.getByRole("dialog", { name: "Command palette" }).waitFor();
  await page.keyboard.type("proj");
  await page.waitForTimeout(400);
  await shoot(page, dir, "90-command-palette", { full: false });
  await page.keyboard.press("Escape");

  await page.keyboard.press("F1");
  await page.getByRole("dialog", { name: "Help" }).waitFor();
  await page.waitForTimeout(500);
  await shoot(page, dir, "91-help-panel", { full: false });
  await page.keyboard.press("Escape");

  await page.getByRole("button", { name: "Help", exact: true }).click();
  await page.waitForTimeout(400);
  await shoot(page, dir, "92-help-menu", { full: false });
  await page.keyboard.press("Escape");

  await open(page, "/student/project/?demo=ana");
  await page.getByText("In progress").first().hover();
  await page.waitForTimeout(500);
  await shoot(page, dir, "93-status-tooltip", { full: false });

  await open(page, "/admin/editions/?demo=marta");
  await page.getByRole("button", { name: "More information" }).first().hover();
  await page.waitForTimeout(500);
  await shoot(page, dir, "94-info-tooltip", { full: false });

  await open(page, "/professor/proposal-review/?id=3&demo=carlos");
  await page.getByRole("button", { name: "Start evaluation" }).click().catch(() => undefined);
  await page.waitForTimeout(700);
  await shoot(page, dir, "95-toast", { full: false });
  await ctx.close();

  // The guided tour starts by itself the first time a person signs in
  const tour = await context(theme, { tour: true });
  await open(tour.page, "/student/?demo=ana", { settle: 2600 });
  await shoot(tour.page, dir, "96-tour-welcome", { full: false });
  await tour.page.getByRole("button", { name: "Next", exact: true }).click();
  await tour.page.waitForTimeout(900);
  await shoot(tour.page, dir, "97-tour-spotlight", { full: false });
  await tour.ctx.close();

  // The signed-out screens: the sign-in form in this theme, and the failure state
  const out = await context(theme);
  await open(out.page, "/login/");
  await out.page.getByLabel("Username").fill("ana");
  await out.page.getByLabel("Password").fill("wrong-password");
  await out.page.getByRole("button", { name: "Sign in" }).click();
  await out.page.waitForTimeout(700);
  await shoot(out.page, dir, "98-login-failure", { full: false });
  await out.ctx.close();
}

await browser.close();
if (errors.length > 0) {
  console.error(`page errors:\n${errors.join("\n")}`);
  process.exit(1);
}
console.log(`screenshots saved to ${root}`);
