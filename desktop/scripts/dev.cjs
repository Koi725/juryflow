"use strict";

// `npm run dev`: starts the client dev server (with its /api proxy), then Electron pointed at it.
const { spawn } = require("node:child_process");
const http = require("node:http");
const path = require("node:path");

const PORT = process.env.CLIENT_PORT || "3000";
const url = `http://localhost:${PORT}`;
const clientDir = path.resolve(__dirname, "..", "..", "client");
const children = [];

function run(command, args, options) {
  const child = spawn(command, args, { stdio: "inherit", ...options });
  children.push(child);
  return child;
}

function stopAll() {
  children.forEach((child) => child.kill());
}

function waitFor(address, attempts = 120) {
  return new Promise((resolve, reject) => {
    const attempt = (left) => {
      http
        .get(address, (response) => {
          response.resume();
          resolve();
        })
        .on("error", () => (left > 0 ? setTimeout(() => attempt(left - 1), 500) : reject(new Error(`${address} did not start`))));
    };
    attempt(attempts);
  });
}

process.on("SIGINT", () => {
  stopAll();
  process.exit(0);
});
process.on("SIGTERM", stopAll);

const client = run("npm", ["run", process.env.DATA_SOURCE === "api" ? "dev:api" : "dev", "--", "--port", PORT], { cwd: clientDir });
client.on("exit", () => process.exit(1));

waitFor(url)
  .then(() => {
    const electron = run(require("electron"), ["."], {
      cwd: path.resolve(__dirname, ".."),
      env: { ...process.env, JURYFLOW_DEV_URL: url },
    });
    electron.on("exit", (code) => {
      stopAll();
      process.exit(code ?? 0);
    });
  })
  .catch((error) => {
    console.error(error.message);
    stopAll();
    process.exit(1);
  });
