"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { externalTarget, isAppUrl } = require("../src/navigation.cjs");

test("only the app origin (and the dev server in development) counts as the app", () => {
  assert.equal(isAppUrl("app://juryflow/student/"), true);
  assert.equal(isAppUrl("app://other/"), false);
  assert.equal(isAppUrl("https://juryflow.example.org/"), false);
  assert.equal(isAppUrl("file:///C:/x.html"), false);
  assert.equal(isAppUrl("http://localhost:3000/login/"), false);
  assert.equal(isAppUrl("http://localhost:3000/login/", "http://localhost:3000"), true);
  assert.equal(isAppUrl("not a url"), false);
});

test("external links open in the system browser only for http, https and mailto", () => {
  assert.equal(externalTarget("https://example.org/page"), "https://example.org/page");
  assert.equal(externalTarget("http://example.org"), "http://example.org/");
  assert.equal(externalTarget("mailto:prof@example.org"), "mailto:prof@example.org");
  assert.equal(externalTarget("file:///C:/Windows/System32/calc.exe"), null);
  assert.equal(externalTarget("javascript:alert(1)"), null);
  assert.equal(externalTarget("ms-msdt:/id"), null);
  assert.equal(externalTarget("nonsense"), null);
});
