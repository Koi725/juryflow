"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const crypto = require("node:crypto");
const { buildCsp, inlineScriptHashes } = require("../src/csp.cjs");

const sha = (text) => `'sha256-${crypto.createHash("sha256").update(text, "utf8").digest("base64")}'`;

test("hashes inline scripts, skips scripts with src and empty blocks", () => {
  const html = `<html><head>
    <script src="/_next/static/chunks/main.js" async></script>
    <script>self.__next_f.push([1,"a"])</script>
    <script id="x" type="application/json">{"a":1}</script>
    <script>self.__next_f.push([1,"a"])</script>
    <script>   </script>
  </head></html>`;

  assert.deepEqual(inlineScriptHashes(html), [sha('self.__next_f.push([1,"a"])'), sha('{"a":1}')]);
});

test("allows only the app itself and the configured API origin", () => {
  const csp = buildCsp({ apiBaseUrl: "https://juryflow.example.org/base", scriptHashes: [sha("x")] });
  const directive = (name) => csp.split("; ").find((part) => part.startsWith(`${name} `));

  assert.equal(directive("default-src"), "default-src 'none'");
  assert.equal(directive("script-src"), `script-src 'self' ${sha("x")}`);
  assert.equal(directive("connect-src"), "connect-src 'self' https://juryflow.example.org");
  assert.equal(directive("frame-ancestors"), "frame-ancestors 'none'");
  assert.equal(directive("object-src"), "object-src 'none'");
  assert.equal(directive("base-uri"), "base-uri 'none'");
  assert.equal(directive("form-action"), "form-action 'none'");
});

test("is strict: no unsafe-inline, no unsafe-eval, no wildcard, no remote hosts besides the API", () => {
  const csp = buildCsp({ apiBaseUrl: "http://localhost:8080" });

  assert.doesNotMatch(csp, /unsafe-inline|unsafe-eval|\*/);
  assert.deepEqual([...csp.matchAll(/https?:\/\/[^\s;]+/g)].map((m) => m[0]), ["http://localhost:8080"]);
});
