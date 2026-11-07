"use strict";

const fs = require("node:fs");
const path = require("node:path");

const FILE_NAME = "juryflow.config.json";

/** Defaults of the desktop app: the real API on the local machine. */
const DEFAULTS = Object.freeze({
  dataSource: "api",
  apiBaseUrl: "http://localhost:8080",
  requestTimeoutMs: 15000,
});

/** Keeps only valid values; returns the problems so the caller can log them. */
function sanitize(raw) {
  const clean = {};
  const warnings = [];
  if (raw === null || typeof raw !== "object" || Array.isArray(raw)) {
    return { clean, warnings: ["the file must contain a JSON object"] };
  }

  if ("dataSource" in raw) {
    if (raw.dataSource === "mock" || raw.dataSource === "api") clean.dataSource = raw.dataSource;
    else warnings.push('dataSource must be "mock" or "api"');
  }
  if ("apiBaseUrl" in raw) {
    try {
      const url = new URL(String(raw.apiBaseUrl));
      if (url.protocol !== "http:" && url.protocol !== "https:") throw new Error("protocol");
      clean.apiBaseUrl = `${url.origin}${url.pathname}`.replace(/\/+$/, "");
    } catch {
      warnings.push("apiBaseUrl must be an http(s) URL such as https://juryflow.example.org");
    }
  }
  if ("requestTimeoutMs" in raw) {
    if (typeof raw.requestTimeoutMs === "number" && Number.isFinite(raw.requestTimeoutMs) && raw.requestTimeoutMs >= 1000) {
      clean.requestTimeoutMs = raw.requestTimeoutMs;
    } else {
      warnings.push("requestTimeoutMs must be a number of at least 1000");
    }
  }
  return { clean, warnings };
}

/**
 * Locations searched, lowest priority first (a later file overrides an earlier one):
 *   1. next to the executable        <exeDir>/juryflow.config.json
 *   2. in the user data folder       <userData>/juryflow.config.json   (%APPDATA%\JuryFlow on Windows)
 *   3. the file named by JURYFLOW_CONFIG
 */
function configLocations({ exeDir, userDataDir, envPath }) {
  return [exeDir && path.join(exeDir, FILE_NAME), userDataDir && path.join(userDataDir, FILE_NAME), envPath].filter(Boolean);
}

function loadRuntimeConfig({ exeDir, userDataDir, envPath, readFile = fs.readFileSync, exists = fs.existsSync } = {}) {
  let config = { ...DEFAULTS };
  const sources = [];
  const warnings = [];

  for (const file of configLocations({ exeDir, userDataDir, envPath })) {
    if (!exists(file)) continue;
    try {
      const { clean, warnings: problems } = sanitize(JSON.parse(readFile(file, "utf8")));
      config = { ...config, ...clean };
      sources.push(file);
      problems.forEach((problem) => warnings.push(`${file}: ${problem}`));
    } catch (error) {
      warnings.push(`${file}: ${error instanceof Error ? error.message : "cannot be read"}`);
    }
  }
  return { config, sources, warnings };
}

/** The origin of the API URL, used in the Content-Security-Policy. */
function apiOrigin(apiBaseUrl) {
  return new URL(apiBaseUrl).origin;
}

module.exports = { DEFAULTS, FILE_NAME, sanitize, configLocations, loadRuntimeConfig, apiOrigin };
