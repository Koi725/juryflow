"use strict";

// Minimal bridge: the app version and the runtime config, read-only. No Node APIs reach the page.
const { contextBridge, ipcRenderer } = require("electron");

const runtime = ipcRenderer.sendSync("juryflow:runtime");

contextBridge.exposeInMainWorld(
  "juryflow",
  Object.freeze({
    appVersion: String(runtime.appVersion),
    config: Object.freeze({ ...runtime.config }),
  }),
);
