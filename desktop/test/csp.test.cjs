"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const crypto = require("node:crypto");
const { buildCsp, inlineScriptHashes, inlineStyleAttributeHashes } = require("../src/csp.cjs");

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

test("hashes each distinct style attribute of a page (the first frame of the entrance animations)", () => {
  const html = `<div style="opacity:0">a</div><p class="x" style="opacity:0;transform:translateY(8px)">b</p>
    <span style='opacity:0'>c</span><div style="opacity:0">d</div><div style="">e</div><div class="no-style"></div>`;

  assert.deepEqual(inlineStyleAttributeHashes(html), [sha("opacity:0"), sha("opacity:0;transform:translateY(8px)")]);
});

test("decodes entities in a style attribute before hashing it, like the browser does", () => {
  assert.deepEqual(inlineStyleAttributeHashes('<i style="font-family:&quot;Inter&quot;, sans-serif"></i>'), [sha('font-family:"Inter", sans-serif')]);
});

test("allows inline style attributes only by hash and only when there are some", () => {
  const withHashes = buildCsp({ apiBaseUrl: "http://localhost:8080", styleAttributeHashes: [sha("opacity:0")] });
  const directive = (csp, name) => csp.split("; ").find((part) => part.startsWith(`${name} `));

  assert.equal(directive(withHashes, "style-src-attr"), `style-src-attr 'unsafe-hashes' ${sha("opacity:0")}`);
  assert.equal(directive(withHashes, "style-src"), "style-src 'self'");
  assert.doesNotMatch(withHashes, /unsafe-inline|unsafe-eval|\*/);
  assert.equal(directive(buildCsp({ apiBaseUrl: "http://localhost:8080" }), "style-src-attr"), undefined);
});
