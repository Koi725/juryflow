"use strict";

// `npm run smoke`: runs Electron against the built client (client/out) and checks the secure setup. Needs `npm run build:client` first.
const { spawnSync } = require("node:child_process");
const path = require("node:path");

const shot = process.env.JURYFLOW_SMOKE_SHOT || path.join(require("node:os").tmpdir(), "juryflow-desktop-smoke.png");
const result = spawnSync(require("electron"), ["."], {
  cwd: path.resolve(__dirname, ".."),
  env: { ...process.env, JURYFLOW_SMOKE: "1", JURYFLOW_SMOKE_SHOT: shot },
  encoding: "utf8",
  timeout: 60000,
});

const line = (result.stdout + result.stderr).split("\n").find((l) => l.includes("SMOKE_RESULT"));
if (result.status !== 0 || !line) {
  console.error(result.stdout, result.stderr);
  console.error(`smoke test failed (exit ${result.status})`);
  process.exit(1);
}
const facts = JSON.parse(line.slice(line.indexOf("{")));
console.log(JSON.stringify(facts, null, 2));
console.log(`screenshot: ${shot}`);
const problems = [];
if (facts.origin !== "app://juryflow") problems.push(`origin is ${facts.origin}`);
if (!facts.heading) problems.push("page did not render");
if (!facts.bridge) problems.push("preload bridge missing");
if (facts.nodeLeak) problems.push("Node APIs are visible to the page");
if (facts.cspMessages.length > 0) problems.push(`${facts.cspMessages.length} CSP violation(s)`);
if (problems.length > 0) {
  console.error(`smoke test problems: ${problems.join("; ")}`);
  process.exit(1);
}
console.log("smoke test passed");
