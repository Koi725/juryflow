"use strict";

// Minimal bridge: the app version, the runtime config (read-only) and "save this file". No Node APIs reach the page.
const { contextBridge, ipcRenderer } = require("electron");

const runtime = ipcRenderer.sendSync("juryflow:runtime");

contextBridge.exposeInMainWorld(
  "juryflow",
  Object.freeze({
    appVersion: String(runtime.appVersion),
    config: Object.freeze({ ...runtime.config }),
    // The page hands over a file name and bytes; the main process shows the Save As dialog and writes the file.
    saveFile: (fileName, data) => ipcRenderer.invoke("juryflow:save-file", String(fileName), data),
  }),
);
