"use strict";

const { APP_HOST } = require("./app-protocol.cjs");

/**
 * True for URLs of the app itself (and of the dev server, in development).
 * Compares scheme and host: URL.origin is "null" for custom schemes outside the browser.
 */
function isAppUrl(url, devUrl) {
  try {
    const parsed = new URL(url);
    if (parsed.protocol === "app:") return parsed.hostname === APP_HOST;
    return devUrl ? parsed.origin === new URL(devUrl).origin : false;
  } catch {
    return false;
  }
}

/** The URL to hand to the system browser, or null when it must not be opened at all. */
function externalTarget(url) {
  try {
    const parsed = new URL(url);
    return ["http:", "https:", "mailto:"].includes(parsed.protocol) ? parsed.href : null;
  } catch {
    return null;
  }
}

module.exports = { isAppUrl, externalTarget };
