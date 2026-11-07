"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");
const { MAX_BYTES, safeFileName, saveFile } = require("../src/save-file.cjs");

const folders = [];
const tmp = () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), "juryflow-save-"));
  folders.push(dir);
  return dir;
};
test.after(() => folders.forEach((dir) => fs.rmSync(dir, { recursive: true, force: true })));

test("file names lose folders and characters Windows rejects", () => {
  assert.equal(safeFileName("minutes-7.pdf"), "minutes-7.pdf");
  assert.equal(safeFileName("../../etc/passwd"), "passwd");
  assert.equal(safeFileName("C:\\Users\\me\\report.pdf"), "report.pdf");
  assert.equal(safeFileName('a<b>c:"d|e?f*.pdf'), "a_b_c__d_e_f_.pdf");
  assert.equal(safeFileName(""), "download");
  assert.equal(safeFileName(".."), "download");
  assert.equal(safeFileName(undefined), "download");
});

test("writes the file where the person chose in the Save As dialog", async () => {
  const dir = tmp();
  const target = path.join(dir, "chosen.pdf");
  const dialog = { showSaveDialog: async (_window, options) => { assert.ok(options.defaultPath.endsWith("minutes-7.pdf")); return { canceled: false, filePath: target }; } };

  const result = await saveFile({ dialog, window: null, defaultDir: dir }, "minutes-7.pdf", new TextEncoder().encode("%PDF-1.4 demo").buffer);

  assert.deepEqual(result, { saved: true, path: target });
  assert.equal(fs.readFileSync(target, "utf8"), "%PDF-1.4 demo");
});

test("saves nothing when the person cancels", async () => {
  const dir = tmp();
  const dialog = { showSaveDialog: async () => ({ canceled: true }) };

  assert.deepEqual(await saveFile({ dialog, window: null, defaultDir: dir }, "a.pdf", new ArrayBuffer(4)), { saved: false });
  assert.deepEqual(fs.readdirSync(dir), []);
});

test("an automated check can skip the dialog and writes into its own folder", async () => {
  const dir = tmp();
  const dialog = { showSaveDialog: async () => assert.fail("the dialog must not open") };

  const result = await saveFile({ dialog, window: null, defaultDir: dir, autoSaveDir: dir }, "../escape.pdf", new TextEncoder().encode("x").buffer);

  assert.equal(result.path, path.join(dir, "escape.pdf"));
});

test("refuses files above the limit", async () => {
  await assert.rejects(saveFile({ dialog: {}, window: null, defaultDir: "." }, "big.bin", new ArrayBuffer(MAX_BYTES + 1)), /too large/);
});
