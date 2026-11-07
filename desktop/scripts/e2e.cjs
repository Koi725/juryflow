"use strict";

// `scripts/client-e2e.sh desktop`: runs the real Electron app in api mode against a running backend (see the script).
// Needs API_URL, DEMO_PASSWORD, JURYFLOW_E2E_USER; the client must be built (client/out).
const { spawnSync } = require("node:child_process");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");

for (const name of ["API_URL", "DEMO_PASSWORD", "JURYFLOW_E2E_USER"]) {
  if (!process.env[name]) throw new Error(`${name} is required`);
}
const work = fs.mkdtempSync(path.join(os.tmpdir(), "juryflow-desktop-e2e-"));
const configFile = path.join(work, "juryflow.config.json");
fs.writeFileSync(configFile, JSON.stringify({ dataSource: "api", apiBaseUrl: process.env.API_URL }));
const saveDir = path.join(work, "saved");
fs.mkdirSync(saveDir);
const shots = path.resolve(__dirname, "..", "..", "client", "screenshots", "e2e");

const result = spawnSync(require("electron"), ["."], {
  cwd: path.resolve(__dirname, ".."),
  env: { ...process.env, JURYFLOW_E2E: "1", JURYFLOW_CONFIG: configFile, JURYFLOW_SAVE_DIR: saveDir, JURYFLOW_E2E_SHOTS: shots },
  encoding: "utf8",
  timeout: 120000,
});
fs.rmSync(work, { recursive: true, force: true });

const output = result.stdout + result.stderr;
const line = output.split("\n").find((l) => l.includes("E2E_RESULT"));
if (!line) {
  console.error(output);
  console.error(`desktop e2e failed (exit ${result.status})`);
  process.exit(1);
}
const facts = JSON.parse(line.slice(line.indexOf("{")));
console.log(JSON.stringify(facts, null, 2));
const problems = [...facts.failures];
if (facts.origin !== "app://juryflow") problems.push(`origin is ${facts.origin}`);
if (facts.cspMessages.length > 0) problems.push(`${facts.cspMessages.length} CSP/CORS console message(s)`);
if (result.status !== 0) problems.push(`exit status ${result.status}`);
if (problems.length > 0) {
  console.error(`desktop e2e problems: ${problems.join("; ")}`);
  process.exit(1);
}
console.log("desktop e2e passed");
