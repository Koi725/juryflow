"use strict";

// Used by scripts/e2e.cjs: drives the real app window against a running backend and prints one JSON line.
// It proves the production setup: page served from app://juryflow, API calls allowed by CORS, login and a data screen work,
// and a file the page downloads is written through the native save bridge.
const fs = require("node:fs");
const path = require("node:path");
const { app } = require("electron");

const TIMEOUT_MS = 60000;

function run(window, runtime) {
  const exec = (code) => window.webContents.executeJavaScript(code);
  const cspMessages = [];
  const failures = [];
  const steps = [];
  window.webContents.on("console-message", (event) => {
    const message = event.message ?? "";
    if (/content security policy|refused to|cors|access-control/i.test(message)) cspMessages.push(message);
  });

  const waitFor = async (expression, what) => {
    const started = Date.now();
    while (Date.now() - started < 20000) {
      if (await exec(expression)) return;
      await new Promise((resolve) => setTimeout(resolve, 150));
    }
    throw new Error(`timed out waiting for ${what}`);
  };
  const shoot = async (name) => {
    const dir = process.env.JURYFLOW_E2E_SHOTS;
    if (!dir) return;
    fs.mkdirSync(dir, { recursive: true });
    fs.writeFileSync(path.join(dir, `${name}.png`), (await window.webContents.capturePage()).toPNG());
  };

  window.webContents.once("did-finish-load", async () => {
    try {
      const user = process.env.JURYFLOW_E2E_USER;
      const password = process.env.DEMO_PASSWORD;
      const apiBaseUrl = runtime.config.apiBaseUrl;

      await waitFor(`document.querySelector("h1")?.textContent === "JuryFlow"`, "the login screen");
      // The first-run guided tour would cover the screens: this profile switches it off.
      await exec(`window.localStorage.setItem("juryflow.tour.disabled", "1")`);
      await shoot("desktop-01-login");
      steps.push("login screen rendered");

      // CORS: an unauthenticated call from app://juryflow must be answered (401), not blocked by the browser.
      const probe = await exec(`fetch(${JSON.stringify(apiBaseUrl + "/api/me")}).then((r) => r.status, (e) => "blocked: " + e.message)`);
      steps.push(`unauthenticated /api/me from the app origin answered ${probe}`);
      if (probe !== 401) failures.push(`CORS probe: expected 401, got ${probe}`);

      await exec(`(() => {
        const set = (el, value) => { Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, "value").set.call(el, value); el.dispatchEvent(new Event("input", { bubbles: true })); };
        set(document.querySelector('input[autocomplete="username"]'), ${JSON.stringify(user)});
        set(document.querySelector('input[type="password"]'), ${JSON.stringify(password)});
        [...document.querySelectorAll("button")].find((b) => b.textContent.trim() === "Sign in").click();
      })()`);
      await waitFor(`/dashboard/i.test(document.querySelector("h1")?.textContent ?? "")`, "the dashboard after login");
      steps.push("signed in through the API (login + /api/me + dashboard data)");
      await shoot("desktop-02-dashboard");

      await exec(`[...document.querySelectorAll('nav a')].find((a) => a.textContent.trim() === "Students").click()`);
      await waitFor(`document.querySelector("h1")?.textContent === "Students administration" && document.body.textContent.includes("Ana Silva")`, "the students list from the API");
      steps.push("opened Students (admin endpoints /api/users, /api/courses, /api/editions) through app://juryflow");
      await shoot("desktop-03-students");

      // The save bridge: fetch a real minutes PDF with the page's own CORS access and hand it to the shell.
      const saved = await exec(`(async () => {
        const base = ${JSON.stringify(apiBaseUrl)};
        const login = await fetch(base + "/api/auth/login", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ username: ${JSON.stringify(user)}, password: ${JSON.stringify(password)} }) });
        const { token } = await login.json();
        const auth = { Authorization: "Bearer " + token };
        const defences = await (await fetch(base + "/api/defences", { headers: auth })).json();
        const done = defences.find((d) => ["GRADED", "CLOSED"].includes(d.project.state));
        if (!done) return { skipped: "no graded project in this database" };
        const response = await fetch(base + "/api/projects/" + done.project.id + "/minutes.pdf", { headers: auth });
        const disposition = response.headers.get("Content-Disposition");
        const blob = await response.blob();
        const name = (/filename="?([^";]+)"?/.exec(disposition ?? "") ?? [])[1] ?? "minutes.pdf";
        const result = await window.juryflow.saveFile(name, await blob.arrayBuffer());
        return { name, disposition, size: blob.size, type: blob.type, result };
      })()`);
      steps.push(`save bridge: ${JSON.stringify(saved)}`);
      if (saved.skipped) {
        steps.push("minutes PDF save not checked (no graded project yet; run the browser e2e first)");
      } else {
        const target = saved.result && saved.result.path;
        if (!saved.disposition) failures.push("Content-Disposition is not exposed to the page (CORS)");
        if (!target || !fs.existsSync(target)) failures.push("the PDF was not written by the shell");
        else if (fs.readFileSync(target).subarray(0, 5).toString("latin1") !== "%PDF-") failures.push("the saved file is not a PDF");
      }

      console.log(`E2E_RESULT ${JSON.stringify({ origin: await exec("location.origin"), steps, failures, cspMessages, runtimeConfig: runtime.config })}`);
      app.exit(failures.length === 0 && cspMessages.length === 0 ? 0 : 1);
    } catch (error) {
      console.error("E2E_FAILED", error.message, JSON.stringify({ steps, failures, cspMessages }));
      await shoot("desktop-failure").catch(() => undefined);
      app.exit(1);
    }
  });
  setTimeout(() => {
    console.error("E2E_TIMEOUT", JSON.stringify({ steps, failures, cspMessages }));
    app.exit(2);
  }, TIMEOUT_MS);
}

module.exports = { run };
