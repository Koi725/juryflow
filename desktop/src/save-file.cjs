"use strict";

const fs = require("node:fs");
const path = require("node:path");

/** Largest file the page may ask the shell to write (deliverables are limited to 25 MB by the server). */
const MAX_BYTES = 100 * 1024 * 1024;

/** A safe file name: no folders, no characters Windows rejects, never empty. */
function safeFileName(name) {
  const base = String(name ?? "").split(/[\\/]/).pop().replace(/[<>:"/\\|?*\u0000-\u001f]/g, "_").trim();
  return base && base !== "." && base !== ".." ? base.slice(0, 120) : "download";
}

/**
 * Asks where to save and writes the file. `dialog.showSaveDialog` is the native Save As dialog.
 * With `autoSaveDir` (set only by the automated smoke check) the dialog is skipped and the file goes into that folder.
 */
async function saveFile({ dialog, window, defaultDir, autoSaveDir }, fileName, data) {
  const bytes = Buffer.from(data);
  if (bytes.length > MAX_BYTES) throw new Error("The file is too large to save");
  const name = safeFileName(fileName);

  let target;
  if (autoSaveDir) {
    target = path.join(autoSaveDir, name);
  } else {
    const result = await dialog.showSaveDialog(window, { defaultPath: path.join(defaultDir, name) });
    if (result.canceled || !result.filePath) return { saved: false };
    target = result.filePath;
  }
  await fs.promises.writeFile(target, bytes);
  return { saved: true, path: target };
}

module.exports = { MAX_BYTES, safeFileName, saveFile };
