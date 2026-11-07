"use strict";

const fs = require("node:fs");
const path = require("node:path");

const APP_HOST = "juryflow";
const APP_ORIGIN = `app://${APP_HOST}`;

const MIME_TYPES = {
  ".html": "text/html; charset=utf-8",
  ".js": "text/javascript; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".json": "application/json; charset=utf-8",
  ".txt": "text/plain; charset=utf-8",
  ".csv": "text/csv; charset=utf-8",
  ".svg": "image/svg+xml",
  ".png": "image/png",
  ".ico": "image/x-icon",
  ".woff2": "font/woff2",
  ".map": "application/json; charset=utf-8",
};

function mimeTypeOf(file) {
  return MIME_TYPES[path.extname(file).toLowerCase()] ?? "application/octet-stream";
}

const isFile = (file) => {
  try {
    return fs.statSync(file).isFile();
  } catch {
    return false;
  }
};

/**
 * Maps an app://juryflow/... URL to a file under rootDir, or null.
 * Directory URLs (/student/) and extension-less URLs (/student) resolve to index.html / .html like the static export.
 * Anything outside rootDir (path traversal, encoded or not) and any other host is refused.
 */
function resolveAppFile(rootDir, requestUrl, exists = isFile) {
  let url;
  try {
    url = new URL(requestUrl);
  } catch {
    return null;
  }
  if (url.protocol !== "app:" || url.hostname !== APP_HOST) return null;

  let pathname;
  try {
    pathname = decodeURIComponent(url.pathname);
  } catch {
    return null;
  }
  if (pathname.includes("\0") || pathname.includes("\\")) return null;

  const root = path.resolve(rootDir);
  const relative = path.posix.normalize(pathname).replace(/^\/+/, "");
  const base = path.resolve(root, relative);
  if (base !== root && !base.startsWith(root + path.sep)) return null;

  const candidates = pathname.endsWith("/") ? [path.join(base, "index.html")] : [base, `${base}.html`, path.join(base, "index.html")];
  return candidates.find((candidate) => (candidate === root || candidate.startsWith(root + path.sep)) && exists(candidate)) ?? null;
}

module.exports = { APP_HOST, APP_ORIGIN, resolveAppFile, mimeTypeOf };
