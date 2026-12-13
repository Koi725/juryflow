"use strict";

const fs = require("node:fs");
const path = require("node:path");
const { app, BrowserWindow, dialog, ipcMain, Menu, protocol, screen, session, shell } = require("electron");
const { APP_ORIGIN, mimeTypeOf, resolveAppFile } = require("./app-protocol.cjs");
const { buildCsp, inlineScriptHashes, inlineStyleAttributeHashes } = require("./csp.cjs");
const { externalTarget, isAppUrl } = require("./navigation.cjs");
const { loadRuntimeConfig } = require("./runtime-config.cjs");
const { saveFile } = require("./save-file.cjs");
const { BACKGROUND, FILE_NAME, MIN_SIZE, readWindowState, restoreWindowState, showWithFade, trackWindowState } = require("./window-state.cjs");

app.setName("JuryFlow");

// app:// behaves like https: a standard, secure origin with fetch support. Must run before "ready".
protocol.registerSchemesAsPrivileged([{ scheme: "app", privileges: { standard: true, secure: true, supportFetchAPI: true } }]);

const testHooks = !app.isPackaged && Boolean(process.env.JURYFLOW_SMOKE || process.env.JURYFLOW_E2E);
const devUrl = process.env.JURYFLOW_DEV_URL || null;
const rootDir = app.isPackaged ? path.join(process.resourcesPath, "client") : path.resolve(__dirname, "..", "..", "client", "out");

let runtime;

function loadRuntime() {
  const loaded = loadRuntimeConfig({
    exeDir: path.dirname(app.getPath("exe")),
    userDataDir: app.getPath("userData"),
    envPath: process.env.JURYFLOW_CONFIG,
  });
  loaded.warnings.forEach((warning) => console.warn(`[config] ${warning}`));
  const config = { ...loaded.config };
  // `next dev` proxies /api itself, so the page uses its own origin (no CORS in development).
  if (devUrl) config.apiBaseUrl = "";
  return { appVersion: app.getVersion(), config, sources: loaded.sources };
}

function registerAppProtocol() {
  protocol.handle("app", async (request) => {
    const headers = { "X-Content-Type-Options": "nosniff", "Cache-Control": "no-store" };
    const file = resolveAppFile(rootDir, request.url);
    if (!file) return new Response("Not found", { status: 404, headers });

    const body = await fs.promises.readFile(file);
    const isHtml = file.endsWith(".html");
    const scriptHashes = isHtml ? inlineScriptHashes(body.toString("utf8")) : [];
    const styleAttributeHashes = isHtml ? inlineStyleAttributeHashes(body.toString("utf8")) : [];
    return new Response(body, {
      headers: {
        ...headers,
        "Content-Type": mimeTypeOf(file),
        "Content-Security-Policy": buildCsp({ apiBaseUrl: runtime.config.apiBaseUrl || "http://localhost:8080", scriptHashes, styleAttributeHashes }),
      },
    });
  });
}

function hardenSession() {
  session.defaultSession.setPermissionRequestHandler((_contents, _permission, callback) => callback(false));
  session.defaultSession.setPermissionCheckHandler(() => false);
}

function openExternally(url) {
  const target = externalTarget(url);
  if (target) void shell.openExternal(target);
}

function createWindow() {
  // The size and position of the last run (the default size the first time, or when the old screen is gone).
  const stateFile = path.join(app.getPath("userData"), FILE_NAME);
  // The test drivers always start from the default size and never write into the real profile.
  const state = testHooks ? restoreWindowState(null, []) : readWindowState(stateFile, screen.getAllDisplays());
  const window = new BrowserWindow({
    width: state.width,
    height: state.height,
    ...(state.x !== undefined && state.y !== undefined ? { x: state.x, y: state.y } : {}),
    minWidth: MIN_SIZE.width,
    minHeight: MIN_SIZE.height,
    show: false,
    backgroundColor: BACKGROUND,
    title: "JuryFlow",
    icon: path.join(__dirname, "..", "build", "icon.png"),
    webPreferences: {
      preload: path.join(__dirname, "preload.cjs"),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      webSecurity: true,
      allowRunningInsecureContent: false,
      spellcheck: false,
    },
  });
  if (process.platform !== "darwin") window.removeMenu();
  if (state.maximized) window.maximize();
  if (!testHooks) trackWindowState(window, stateFile);
  // Nothing is shown until the first page is ready, and then it fades in (the test drivers skip the fade).
  window.once("ready-to-show", () => (testHooks ? window.show() : showWithFade(window)));

  // Links to other sites open in the system browser; the app window never leaves the app.
  window.webContents.setWindowOpenHandler(({ url }) => {
    openExternally(url);
    return { action: "deny" };
  });
  window.webContents.on("will-navigate", (event, url) => {
    if (!isAppUrl(url, devUrl)) {
      event.preventDefault();
      openExternally(url);
    }
  });

  void window.loadURL(devUrl ?? `${APP_ORIGIN}/`);
  return window;
}

if (!app.requestSingleInstanceLock()) {
  app.quit();
} else {
  app.on("web-contents-created", (_event, contents) => {
    contents.on("will-attach-webview", (event) => event.preventDefault());
  });

  app.whenReady().then(() => {
    runtime = loadRuntime();
    ipcMain.on("juryflow:runtime", (event) => {
      event.returnValue = isAppUrl(event.senderFrame?.url ?? "", devUrl) ? { appVersion: runtime.appVersion, config: runtime.config } : { appVersion: "", config: {} };
    });
    ipcMain.handle("juryflow:save-file", (event, fileName, data) => {
      if (!isAppUrl(event.senderFrame?.url ?? "", devUrl)) throw new Error("Not allowed");
      const window = BrowserWindow.fromWebContents(event.sender);
      return saveFile(
        { dialog, window, defaultDir: app.getPath("downloads"), autoSaveDir: testHooks ? process.env.JURYFLOW_SAVE_DIR : undefined },
        fileName,
        data,
      );
    });
    hardenSession();
    registerAppProtocol();
    if (process.platform === "darwin") Menu.setApplicationMenu(Menu.buildFromTemplate([{ role: "appMenu" }, { role: "editMenu" }, { role: "viewMenu" }, { role: "windowMenu" }]));

    const window = createWindow();
    // The smoke and e2e drivers are test tools: they are not part of the installer and never run from a packaged app.
    if (testHooks && process.env.JURYFLOW_SMOKE) require("./smoke.cjs").run(window, runtime);
    if (testHooks && process.env.JURYFLOW_E2E) require("./e2e.cjs").run(window, runtime);

    app.on("activate", () => {
      if (BrowserWindow.getAllWindows().length === 0) createWindow();
    });
  });

  app.on("second-instance", () => {
    const [window] = BrowserWindow.getAllWindows();
    if (window) {
      if (window.isMinimized()) window.restore();
      window.focus();
    }
  });
  app.on("window-all-closed", () => {
    if (process.platform !== "darwin") app.quit();
  });
}
