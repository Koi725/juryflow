// Smoke test of the INSTALLED Windows app, run on a Windows machine by .github/workflows/desktop-windows.yml:
//   1. install the NSIS installer silently (/S) into a throw-away folder,
//   2. start the installed JuryFlow.exe with a debugging port and attach Playwright to its window (over CDP),
//   3. assert the window shows the app from app://juryflow and has rendered the login screen, save a screenshot,
//   4. quit the app and uninstall it silently, and assert the files are gone.
//
//   node scripts/installed-smoke.mjs --installer dist/JuryFlow-Setup-1.0.0-x64.exe [--dir <install folder>] [--shot <png>]
//
// For trying the window checks on another system (no installer): --launch <executable> [--launch-arg <arg> ...]
// starts that program instead of installing, and does not uninstall anything.
import { spawn, spawnSync } from "node:child_process";
import { existsSync, mkdtempSync, mkdirSync, rmSync, writeFileSync } from "node:fs";
import { createRequire } from "node:module";
import { tmpdir } from "node:os";
import path from "node:path";
import { fileURLToPath } from "node:url";

const here = path.dirname(fileURLToPath(import.meta.url));
// Playwright is a dependency of the client (its Chromium download is not needed: the app's own Chromium is used over CDP).
const { chromium } = createRequire(import.meta.url)(path.resolve(here, "..", "..", "client", "node_modules", "playwright"));

function parse(argv) {
  const options = { launchArgs: [] };
  for (let i = 0; i < argv.length; i += 1) {
    const key = argv[i];
    const value = argv[i + 1];
    if (key === "--installer") options.installer = value;
    else if (key === "--dir") options.dir = value;
    else if (key === "--shot") options.shot = value;
    else if (key === "--launch") options.launch = value;
    else if (key === "--launch-arg") options.launchArgs.push(value);
    else if (key === "--port") options.port = Number(value);
    else throw new Error(`unknown argument ${key}`);
    i += 1;
  }
  return options;
}

const options = parse(process.argv.slice(2));
if (!options.installer && !options.launch) throw new Error("pass --installer <setup.exe> (or --launch <executable> to skip the installation)");

const work = mkdtempSync(path.join(tmpdir(), "juryflow-installed-smoke-"));
const installDir = path.resolve(options.dir ?? path.join(work, "app"));
const shot = path.resolve(options.shot ?? path.join(work, "installed-app.png"));
const port = options.port ?? 9333;
const exeName = "JuryFlow.exe";
const problems = [];
const log = (message) => console.log(`[installed-smoke] ${message}`);

/** Runs a program to completion with the arguments passed untouched (NSIS options such as /D= must not be quoted). */
function run(file, args) {
  log(`${file} ${args.join(" ")}`);
  const result = spawnSync(file, args, { windowsVerbatimArguments: true, stdio: "inherit", timeout: 180_000 });
  if (result.error) throw result.error;
  return result.status;
}

async function waitFor(check, what, timeoutMs = 60_000) {
  const started = Date.now();
  let last;
  while (Date.now() - started < timeoutMs) {
    try {
      const value = await check();
      if (value) return value;
    } catch (error) {
      last = error;
    }
    await new Promise((resolve) => setTimeout(resolve, 500));
  }
  throw new Error(`timed out waiting for ${what}${last ? ` (${last.message})` : ""}`);
}

let child;
try {
  let program = options.launch;
  if (options.installer) {
    const status = run(path.resolve(options.installer), ["/S", `/D=${installDir}`]);
    if (status !== 0) throw new Error(`the installer exited with ${status}`);
    program = path.join(installDir, exeName);
    if (!existsSync(program)) throw new Error(`${exeName} is not in ${installDir} after the installation`);
    log(`installed to ${installDir}`);
  }

  // The app starts in api mode; nothing listens at this address, which is fine for the login screen.
  const configFile = path.join(work, "juryflow.config.json");
  writeFileSync(configFile, JSON.stringify({ dataSource: "api", apiBaseUrl: "http://127.0.0.1:9" }));
  child = spawn(program, [...options.launchArgs, `--remote-debugging-port=${port}`], {
    env: { ...process.env, JURYFLOW_CONFIG: configFile },
    stdio: "inherit",
  });
  child.on("error", (error) => problems.push(`could not start the app: ${error.message}`));

  await waitFor(async () => (await fetch(`http://127.0.0.1:${port}/json/version`)).ok, "the app to open its debugging port");
  const browser = await chromium.connectOverCDP(`http://127.0.0.1:${port}`);
  const page = await waitFor(() => browser.contexts().flatMap((context) => context.pages()).find((candidate) => candidate.url().startsWith("app://")), "the app window");

  const facts = await waitFor(async () => {
    const found = await page.evaluate(() => ({
      url: location.href,
      origin: location.origin,
      heading: document.querySelector("h1")?.textContent ?? null,
      username: Boolean(document.querySelector('input[autocomplete="username"]')),
      password: Boolean(document.querySelector('input[type="password"]')),
      bridge: Boolean(window.juryflow),
    }));
    return found.heading ? found : null;
  }, "the login screen to render");
  log(JSON.stringify(facts));

  mkdirSync(path.dirname(shot), { recursive: true });
  await page.screenshot({ path: shot });
  log(`screenshot: ${shot}`);

  if (facts.origin !== "app://juryflow") problems.push(`the window origin is ${facts.origin}, expected app://juryflow`);
  if (facts.heading !== "JuryFlow") problems.push(`the heading is ${JSON.stringify(facts.heading)}, expected "JuryFlow"`);
  if (!facts.username || !facts.password) problems.push("the login form is not on the page");
  if (!facts.bridge) problems.push("the preload bridge is missing");
  await browser.close();
} catch (error) {
  problems.push(error.message);
} finally {
  if (child && child.exitCode === null) {
    if (process.platform === "win32") spawnSync("taskkill", ["/PID", String(child.pid), "/T", "/F"], { stdio: "ignore" });
    else child.kill("SIGKILL");
  }
  if (options.installer && existsSync(path.join(installDir, "Uninstall JuryFlow.exe"))) {
    // "_?=<dir>" makes the NSIS uninstaller run in this process instead of copying itself away and returning at once.
    const status = run(path.join(installDir, "Uninstall JuryFlow.exe"), ["/S", `_?=${installDir}`]);
    if (status !== 0) problems.push(`the uninstaller exited with ${status}`);
    if (existsSync(path.join(installDir, exeName))) problems.push(`${exeName} is still in ${installDir} after the uninstallation`);
    else log("uninstalled");
    rmSync(installDir, { recursive: true, force: true });
  }
  rmSync(work, { recursive: true, force: true, maxRetries: 3 });
}

if (problems.length > 0) {
  console.error(`installed-smoke FAILED:\n${problems.join("\n")}`);
  process.exit(1);
}
console.log("installed-smoke passed");
