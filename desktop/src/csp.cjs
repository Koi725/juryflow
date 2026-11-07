"use strict";

const crypto = require("node:crypto");
const { apiOrigin } = require("./runtime-config.cjs");

/** SHA-256 CSP source expressions for the inline <script> blocks of a page (the Next.js bootstrap data). */
function inlineScriptHashes(html) {
  const hashes = new Set();
  const pattern = /<script\b([^>]*)>([\s\S]*?)<\/script>/gi;
  for (const [, attributes, body] of html.matchAll(pattern)) {
    if (/\bsrc\s*=/i.test(attributes) || body.trim() === "") continue;
    hashes.add(`'sha256-${crypto.createHash("sha256").update(body, "utf8").digest("base64")}'`);
  }
  return [...hashes];
}

/**
 * Strict policy: the app itself and the configured API origin, nothing else.
 * No 'unsafe-inline', no 'unsafe-eval', no remote scripts, styles, images, fonts or frames.
 * Inline scripts are allowed only by hash.
 */
function buildCsp({ apiBaseUrl, scriptHashes = [] }) {
  const directives = [
    ["default-src", "'none'"],
    ["script-src", ["'self'", ...scriptHashes].join(" ")],
    ["style-src", "'self'"],
    ["img-src", "'self' data:"],
    ["font-src", "'self'"],
    ["connect-src", ["'self'", apiOrigin(apiBaseUrl)].join(" ")],
    ["base-uri", "'none'"],
    ["form-action", "'none'"],
    ["frame-ancestors", "'none'"],
    ["object-src", "'none'"],
  ];
  return directives.map(([name, value]) => `${name} ${value}`).join("; ");
}

module.exports = { inlineScriptHashes, buildCsp };
