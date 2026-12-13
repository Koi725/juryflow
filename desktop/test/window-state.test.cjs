"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");
const { DEFAULT_SIZE, MIN_SIZE, captureWindowState, isOnADisplay, readWindowState, restoreWindowState, showWithFade, trackWindowState, writeWindowState } = require("../src/window-state.cjs");

const display = { workArea: { x: 0, y: 0, width: 1920, height: 1040 } };
const folders = [];
const tmp = () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), "juryflow-window-"));
  folders.push(dir);
  return dir;
};
test.after(() => folders.forEach((dir) => fs.rmSync(dir, { recursive: true, force: true })));

test("the minimum size matches the page: no mobile layout below 1200 px", () => {
  assert.deepEqual(MIN_SIZE, { width: 1200, height: 700 });
  assert.ok(DEFAULT_SIZE.width >= MIN_SIZE.width && DEFAULT_SIZE.height >= MIN_SIZE.height);
});

test("starts with the default size and no position when nothing was stored", () => {
  const state = restoreWindowState(null, [display]);

  assert.deepEqual(state, { ...DEFAULT_SIZE, maximized: false });
  assert.equal("x" in state, false);
});

test("restores the stored size and position", () => {
  const state = restoreWindowState({ x: 100, y: 80, width: 1500, height: 900, maximized: true }, [display]);

  assert.deepEqual(state, { x: 100, y: 80, width: 1500, height: 900, maximized: true });
});

test("never restores a window smaller than the minimum", () => {
  const state = restoreWindowState({ x: 0, y: 0, width: 400, height: 300 }, [display]);

  assert.equal(state.width, MIN_SIZE.width);
  assert.equal(state.height, MIN_SIZE.height);
});

test("forgets a position that is no longer on any display (a monitor was unplugged)", () => {
  const state = restoreWindowState({ x: 4000, y: 100, width: 1300, height: 800 }, [display]);

  assert.equal(state.width, 1300);
  assert.equal("x" in state, false);
  assert.equal("y" in state, false);
});

test("ignores garbage in the stored state", () => {
  for (const junk of ["text", 42, [], { width: "wide", height: null, x: NaN, y: Infinity }]) {
    const state = restoreWindowState(junk, [display]);
    assert.equal(state.width, DEFAULT_SIZE.width);
    assert.equal(state.height, DEFAULT_SIZE.height);
    assert.equal(state.maximized, false);
  }
});

test("a window with only a sliver on a display counts as off screen", () => {
  assert.equal(isOnADisplay({ x: 1900, y: 100, width: 1300, height: 800 }, [display]), false);
  assert.equal(isOnADisplay({ x: 1000, y: 100, width: 1300, height: 800 }, [display]), true);
  assert.equal(isOnADisplay({ x: -1500, y: 100, width: 1300, height: 800 }, [display, { bounds: { x: -1920, y: 0, width: 1920, height: 1080 } }]), true);
});

test("writes and reads the state, and survives a missing or damaged file", () => {
  const file = path.join(tmp(), "nested", "window-state.json");
  assert.deepEqual(readWindowState(file, [display]), { ...DEFAULT_SIZE, maximized: false });

  writeWindowState(file, { x: 10, y: 20, width: 1400, height: 820, maximized: false });
  assert.deepEqual(readWindowState(file, [display]), { x: 10, y: 20, width: 1400, height: 820, maximized: false });

  fs.writeFileSync(file, "{ not json");
  assert.deepEqual(readWindowState(file, [display]), { ...DEFAULT_SIZE, maximized: false });
});

test("failing to save never throws", () => {
  const dir = tmp();
  const blocker = path.join(dir, "file");
  fs.writeFileSync(blocker, "x");

  assert.doesNotThrow(() => writeWindowState(path.join(blocker, "inside", "state.json"), { width: 1 }));
});

const fakeWindow = (overrides = {}) => {
  const handlers = {};
  return {
    handlers,
    maximized: false,
    minimized: false,
    destroyed: false,
    bounds: { x: 5, y: 6, width: 1300, height: 800 },
    on(event, handler) { handlers[event] = handler; },
    isMaximized() { return this.maximized; },
    isMinimized() { return this.minimized; },
    isFullScreen() { return false; },
    isDestroyed() { return this.destroyed; },
    getBounds() { return this.bounds; },
    getNormalBounds() { return this.bounds; },
    ...overrides,
  };
};

test("captures the normal bounds and whether the window is maximised", () => {
  const window = fakeWindow({ maximized: true });

  assert.deepEqual(captureWindowState(window), { x: 5, y: 6, width: 1300, height: 800, maximized: true });
});

test("saves after the window stops moving, and once more when it closes", () => {
  const file = path.join(tmp(), "state.json");
  const window = fakeWindow();
  const scheduled = [];
  const cancelled = [];
  trackWindowState(window, file, { delayMs: 400, schedule: (fn, ms) => { scheduled.push({ fn, ms }); return scheduled.length; }, cancel: (id) => cancelled.push(id) });

  window.handlers.resize();
  window.bounds = { x: 7, y: 8, width: 1400, height: 850 };
  window.handlers.move();
  assert.equal(scheduled.length, 2);
  assert.deepEqual(cancelled, [1]); // the first save was replaced by the second
  assert.equal(scheduled[1].ms, 400);
  assert.equal(fs.existsSync(file), false);

  scheduled[1].fn();
  assert.deepEqual(JSON.parse(fs.readFileSync(file, "utf8")), { x: 7, y: 8, width: 1400, height: 850, maximized: false });

  window.bounds = { x: 9, y: 9, width: 1500, height: 900 };
  window.handlers.close();
  assert.equal(JSON.parse(fs.readFileSync(file, "utf8")).width, 1500);
});

test("does not save a minimised window (its bounds are meaningless)", () => {
  const file = path.join(tmp(), "state.json");
  const window = fakeWindow({ minimized: true });
  trackWindowState(window, file);

  window.handlers.close();

  assert.equal(fs.existsSync(file), false);
});

test("shows the window with a fade from transparent to opaque", () => {
  const opacities = [];
  const queue = [];
  let shown = false;
  const window = { setOpacity: (value) => opacities.push(value), show: () => { shown = true; }, isDestroyed: () => false };

  showWithFade(window, { durationMs: 160, steps: 4, schedule: (fn) => queue.push(fn) });
  assert.equal(shown, true);
  while (queue.length > 0) queue.shift()();

  assert.deepEqual(opacities, [0, 0.25, 0.5, 0.75, 1]);
});

test("the fade works on platforms without opacity and stops when the window is gone", () => {
  const queue = [];
  let shown = false;
  showWithFade({ show: () => { shown = true; }, isDestroyed: () => false }, { schedule: (fn) => queue.push(fn) });
  while (queue.length > 0) queue.shift()();
  assert.equal(shown, true);

  const calls = [];
  const gone = { setOpacity: (value) => calls.push(value), show: () => undefined, isDestroyed: () => true };
  const later = [];
  showWithFade(gone, { schedule: (fn) => later.push(fn) });
  later.shift()();
  assert.deepEqual(calls, [0]);
});
