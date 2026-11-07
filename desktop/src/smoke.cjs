"use strict";

// Self-check used by `npm run smoke`: loads the app, collects CSP violations and page facts, prints JSON and quits.
const fs = require("node:fs");
const { app } = require("electron");

function run(window, runtime) {
  const cspMessages = [];
  window.webContents.on("console-message", (event) => {
    const message = event.message ?? "";
    if (/content security policy|refused to/i.test(message)) cspMessages.push(message);
  });

  window.webContents.once("did-finish-load", async () => {
    try {
      await new Promise((resolve) => setTimeout(resolve, 1500));
      const facts = await window.webContents.executeJavaScript(`({
        url: location.href,
        origin: location.origin,
        heading: document.querySelector("h1")?.textContent ?? null,
        bridge: window.juryflow ? { appVersion: window.juryflow.appVersion, config: window.juryflow.config } : null,
        nodeLeak: typeof require !== "undefined" || typeof process !== "undefined",
      })`);
      const outFile = process.env.JURYFLOW_SMOKE_SHOT;
      if (outFile) fs.writeFileSync(outFile, (await window.webContents.capturePage()).toPNG());
      console.log(`SMOKE_RESULT ${JSON.stringify({ ...facts, runtimeConfig: runtime.config, cspMessages })}`);
      app.exit(0);
    } catch (error) {
      console.error("SMOKE_FAILED", error);
      app.exit(1);
    }
  });
  setTimeout(() => {
    console.error("SMOKE_TIMEOUT");
    app.exit(2);
  }, 30000);
}

module.exports = { run };
