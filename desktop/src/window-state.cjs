"use strict";

const fs = require("node:fs");
const path = require("node:path");

const DEFAULT_SIZE = { width: 1360, height: 860 };
/** The app has no mobile layout (the page is at least 1200 px wide): the window never gets smaller than this. */
const MIN_SIZE = { width: 1200, height: 700 };
/** The splash and the sign-in hero are dark: a window that is still empty is the same colour, so nothing flashes white. */
const BACKGROUND = "#0f1530";
const FILE_NAME = "window-state.json";

const isNumber = (value) => typeof value === "number" && Number.isFinite(value);

/** True when at least a 100 x 50 piece of the window is on one of the displays (a monitor may have been unplugged). */
function isOnADisplay(bounds, displays) {
  return displays.some((display) => {
    const area = display.workArea ?? display.bounds;
    const width = Math.min(bounds.x + bounds.width, area.x + area.width) - Math.max(bounds.x, area.x);
    const height = Math.min(bounds.y + bounds.height, area.y + area.height) - Math.max(bounds.y, area.y);
    return width >= 100 && height >= 50;
  });
}

/**
 * Turns what was stored into window options: the default size when nothing usable was stored, the remembered size
 * (never below the minimum), and the remembered position only while it is still on a display.
 */
function restoreWindowState(stored, displays) {
  const state = { ...DEFAULT_SIZE, maximized: false };
  if (!stored || typeof stored !== "object") return state;

  if (isNumber(stored.width) && isNumber(stored.height)) {
    state.width = Math.max(MIN_SIZE.width, Math.round(stored.width));
    state.height = Math.max(MIN_SIZE.height, Math.round(stored.height));
  }
  if (isNumber(stored.x) && isNumber(stored.y) && isOnADisplay({ x: stored.x, y: stored.y, width: state.width, height: state.height }, displays)) {
    state.x = Math.round(stored.x);
    state.y = Math.round(stored.y);
  }
  state.maximized = stored.maximized === true;
  return state;
}

function readWindowState(file, displays) {
  try {
    return restoreWindowState(JSON.parse(fs.readFileSync(file, "utf8")), displays);
  } catch {
    return restoreWindowState(null, displays); // missing or damaged file: start with the defaults
  }
}

function writeWindowState(file, state) {
  try {
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, JSON.stringify(state));
  } catch {
    // The position is a convenience; failing to save it must never stop the app.
  }
}

/** The state to keep: the normal (not maximised, not minimised) bounds, and whether the window is maximised. */
function captureWindowState(window) {
  const maximized = window.isMaximized();
  const bounds = window.getNormalBounds ? window.getNormalBounds() : window.getBounds();
  return { x: bounds.x, y: bounds.y, width: bounds.width, height: bounds.height, maximized };
}

/** Saves the window's size and position now and then (while it moves or resizes) and when it closes. */
function trackWindowState(window, file, { delayMs = 400, schedule = setTimeout, cancel = clearTimeout } = {}) {
  let timer = null;
  const save = () => {
    if (window.isDestroyed() || window.isMinimized() || window.isFullScreen()) return;
    writeWindowState(file, captureWindowState(window));
  };
  const later = () => {
    if (timer) cancel(timer);
    timer = schedule(save, delayMs);
  };
  window.on("resize", later);
  window.on("move", later);
  window.on("close", () => {
    if (timer) cancel(timer);
    save();
  });
}

/** Shows the window with a short fade (where the platform supports opacity). */
function showWithFade(window, { durationMs = 220, steps = 8, schedule = setTimeout } = {}) {
  window.setOpacity?.(0);
  window.show();
  let step = 0;
  const tick = () => {
    step += 1;
    if (window.isDestroyed()) return;
    window.setOpacity?.(Math.min(1, step / steps));
    if (step < steps) schedule(tick, durationMs / steps);
  };
  schedule(tick, durationMs / steps);
}

module.exports = { BACKGROUND, DEFAULT_SIZE, FILE_NAME, MIN_SIZE, captureWindowState, isOnADisplay, readWindowState, restoreWindowState, showWithFade, trackWindowState, writeWindowState };
