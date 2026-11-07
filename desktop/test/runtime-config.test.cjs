"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const path = require("node:path");
const { DEFAULTS, FILE_NAME, apiOrigin, configLocations, loadRuntimeConfig, sanitize } = require("../src/runtime-config.cjs");

/** An in-memory file system for loadRuntimeConfig. */
function fakeFs(files) {
  return { exists: (file) => file in files, readFile: (file) => files[file] };
}

const exeDir = path.join("C:", "Apps", "JuryFlow");
const userDataDir = path.join("C:", "Users", "x", "AppData", "Roaming", "JuryFlow");
const exeFile = path.join(exeDir, FILE_NAME);
const userFile = path.join(userDataDir, FILE_NAME);

test("without any file the defaults are used: the real API on this machine", () => {
  const { config, sources, warnings } = loadRuntimeConfig({ exeDir, userDataDir, ...fakeFs({}) });

  assert.deepEqual(config, DEFAULTS);
  assert.equal(config.dataSource, "api");
  assert.equal(config.apiBaseUrl, "http://localhost:8080");
  assert.deepEqual(sources, []);
  assert.deepEqual(warnings, []);
});

test("one build can point to another server by dropping a file next to the executable", () => {
  const { config, sources } = loadRuntimeConfig({
    exeDir,
    userDataDir,
    ...fakeFs({ [exeFile]: JSON.stringify({ apiBaseUrl: "https://juryflow.example.org/", dataSource: "api" }) }),
  });

  assert.equal(config.apiBaseUrl, "https://juryflow.example.org");
  assert.deepEqual(sources, [exeFile]);
});

test("the user data file overrides the one next to the executable, and JURYFLOW_CONFIG overrides both", () => {
  const envPath = path.join("D:", "custom.json");
  const files = {
    [exeFile]: JSON.stringify({ apiBaseUrl: "https://prod.example.org", requestTimeoutMs: 20000 }),
    [userFile]: JSON.stringify({ apiBaseUrl: "https://staging.example.org" }),
    [envPath]: JSON.stringify({ dataSource: "mock" }),
  };

  const { config } = loadRuntimeConfig({ exeDir, userDataDir, envPath, ...fakeFs(files) });

  assert.deepEqual(config, { dataSource: "mock", apiBaseUrl: "https://staging.example.org", requestTimeoutMs: 20000 });
  assert.deepEqual(configLocations({ exeDir, userDataDir, envPath }), [exeFile, userFile, envPath]);
});

test("invalid values are ignored with a warning and the rest of the file still applies", () => {
  const { config, warnings } = loadRuntimeConfig({
    exeDir,
    userDataDir,
    ...fakeFs({ [userFile]: JSON.stringify({ dataSource: "sqlite", apiBaseUrl: "ftp://x", requestTimeoutMs: 5, requestTimeoutMsX: 1 }) }),
  });

  assert.deepEqual(config, DEFAULTS);
  assert.equal(warnings.length, 3);
});

test("a file that is not valid JSON is reported, not fatal", () => {
  const { config, warnings } = loadRuntimeConfig({ exeDir, userDataDir, ...fakeFs({ [exeFile]: "{ nope" }) });

  assert.deepEqual(config, DEFAULTS);
  assert.match(warnings[0], new RegExp(FILE_NAME));
});

test("a file that is not an object is reported", () => {
  assert.match(sanitize([1, 2]).warnings[0], /JSON object/);
  assert.match(sanitize(null).warnings[0], /JSON object/);
});

test("the API URL is normalised and its origin is extracted", () => {
  assert.equal(sanitize({ apiBaseUrl: "http://localhost:8080///" }).clean.apiBaseUrl, "http://localhost:8080");
  assert.equal(sanitize({ apiBaseUrl: "https://host.example.org/juryflow/" }).clean.apiBaseUrl, "https://host.example.org/juryflow");
  assert.equal(apiOrigin("https://host.example.org/juryflow"), "https://host.example.org");
});
