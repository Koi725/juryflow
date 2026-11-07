"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const path = require("node:path");
const { APP_ORIGIN, mimeTypeOf, resolveAppFile } = require("../src/app-protocol.cjs");

const root = path.resolve("/srv/client/out");
const files = new Set(
  ["index.html", "login/index.html", "student/index.html", "student/project/index.html", "404.html", "_next/static/chunks/app.js", "samples/students-sample.csv"].map((f) =>
    path.join(root, f),
  ),
);
const exists = (file) => files.has(file);
const resolve = (url) => resolveAppFile(root, url, exists);

test("the app origin is exactly app://juryflow", () => {
  assert.equal(APP_ORIGIN, "app://juryflow");
});

test("resolves the root, directory URLs and extension-less URLs like the static export", () => {
  assert.equal(resolve("app://juryflow/"), path.join(root, "index.html"));
  assert.equal(resolve("app://juryflow/student/"), path.join(root, "student", "index.html"));
  assert.equal(resolve("app://juryflow/student"), path.join(root, "student", "index.html"));
  assert.equal(resolve("app://juryflow/student/project/?id=3"), path.join(root, "student", "project", "index.html"));
  assert.equal(resolve("app://juryflow/404"), path.join(root, "404.html"));
});

test("serves static assets", () => {
  assert.equal(resolve("app://juryflow/_next/static/chunks/app.js"), path.join(root, "_next", "static", "chunks", "app.js"));
  assert.equal(resolve("app://juryflow/samples/students-sample.csv"), path.join(root, "samples", "students-sample.csv"));
});

test("returns null for unknown files", () => {
  assert.equal(resolve("app://juryflow/nope.js"), null);
  assert.equal(resolve("app://juryflow/admin/"), null);
});

test("never resolves outside the root, whatever the traversal trick", () => {
  // Even when every file "exists", a result must stay inside root: dot segments are collapsed, never followed upwards.
  for (const url of [
    "app://juryflow/../secret.txt",
    "app://juryflow/student/../../secret.txt",
    "app://juryflow/%2e%2e/secret.txt",
    "app://juryflow/%2E%2E%2Fsecret.txt",
    "app://juryflow/..%2f..%2f..%2fetc/passwd",
    "app://juryflow/....//secret.txt",
  ]) {
    const result = resolveAppFile(root, url, () => true);
    assert.ok(result === null || result.startsWith(root + path.sep), `${url} -> ${result}`);
  }
});

test("refuses backslashes and null bytes outright", () => {
  assert.equal(resolveAppFile(root, "app://juryflow/..%5Csecret.txt", () => true), null);
  assert.equal(resolveAppFile(root, "app://juryflow/a%5Cb", () => true), null);
  assert.equal(resolveAppFile(root, "app://juryflow/a%00b", () => true), null);
});

test("refuses other hosts, other schemes and malformed URLs", () => {
  assert.equal(resolveAppFile(root, "app://evil/", () => true), null);
  assert.equal(resolveAppFile(root, "https://juryflow/", () => true), null);
  assert.equal(resolveAppFile(root, "file:///etc/passwd", () => true), null);
  assert.equal(resolveAppFile(root, "not a url", () => true), null);
  assert.equal(resolveAppFile(root, "app://juryflow/%E0%A4%A", () => true), null);
});

test("knows the content types of the export", () => {
  assert.equal(mimeTypeOf("index.html"), "text/html; charset=utf-8");
  assert.equal(mimeTypeOf("a.js"), "text/javascript; charset=utf-8");
  assert.equal(mimeTypeOf("a.css"), "text/css; charset=utf-8");
  assert.equal(mimeTypeOf("a.unknown"), "application/octet-stream");
});
