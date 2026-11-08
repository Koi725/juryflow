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

const decodeAttribute = (value) => value.replace(/&quot;/g, '"').replace(/&#x27;|&#39;/g, "'").replace(/&lt;/g, "<").replace(/&gt;/g, ">").replace(/&amp;/g, "&");

/**
 * SHA-256 CSP source expressions for the style="..." attributes written in a page. The static export contains the first
 * frame of the entrance animations (for example opacity:0) as inline styles; each exact value is allowed by hash,
 * so no other inline style is. Styles set later by scripts (CSSOM) are not affected by the policy.
 */
function inlineStyleAttributeHashes(html) {
  const hashes = new Set();
  for (const [, , value] of html.matchAll(/<[a-z][^>]*?\sstyle=(["'])(.*?)\1/gis)) {
    if (value.trim() === "") continue;
    hashes.add(`'sha256-${crypto.createHash("sha256").update(decodeAttribute(value), "utf8").digest("base64")}'`);
  }
  return [...hashes];
}

/**
 * Strict policy: the app itself and the configured API origin, nothing else.
 * No 'unsafe-inline', no 'unsafe-eval', no remote scripts, styles, images, fonts or frames.
 * Inline scripts and inline style attributes are allowed only by hash.
 */
function buildCsp({ apiBaseUrl, scriptHashes = [], styleAttributeHashes = [] }) {
  const directives = [
    ["default-src", "'none'"],
    ["script-src", ["'self'", ...scriptHashes].join(" ")],
    ["style-src", "'self'"],
    ...(styleAttributeHashes.length > 0 ? [["style-src-attr", ["'unsafe-hashes'", ...styleAttributeHashes].join(" ")]] : []),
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

module.exports = { inlineScriptHashes, inlineStyleAttributeHashes, buildCsp };
