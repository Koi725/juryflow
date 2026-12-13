# JuryFlow desktop (Electron, Windows)

A thin Electron shell around the client's static export. The page is loaded from the custom protocol **`app://juryflow`**, so the origin of the app is exactly `app://juryflow` (the server must allow it with CORS).

## Run in development

```bash
cd desktop
npm install
npm run dev                 # starts the client dev server and Electron pointed at it
DATA_SOURCE=api npm run dev # same, against the real API (client dev server proxies /api to :8080)
```

`npm test` runs the shell's unit tests (Node's built-in runner, no install needed): config loading, CSP, protocol path handling and the navigation policy.

`npm run build:client && npm run smoke` launches the real app once against the built client and checks the secure setup (origin, rendering, preload bridge, no Node APIs in the page, no CSP violations).

### Check against a real backend

`scripts/client-e2e.sh up` starts the demo backend (docker, throwaway), `scripts/client-e2e.sh run` runs the browser lifecycle test, then `scripts/client-e2e.sh desktop` runs the **Electron app in api mode** (config file with the server URL) against it and checks, through `app://juryflow`: the login screen renders, an unauthenticated call is answered (CORS allows the app origin), sign-in works, the Students screen loads admin data, and a real `minutes.pdf` fetched by the page is written by the save bridge (`Content-Disposition` must be exposed by CORS). It needs the server's `CORS_ALLOWED_ORIGINS` to include `app://juryflow` (the default does). Screenshots go to `client/screenshots/e2e/desktop-*.png`.

## Window

The window is created hidden (in the colour of the splash, so nothing flashes white) and fades in once the first page is ready. It cannot be made smaller than 1200 x 700 (the page has no mobile layout). Its size, position and maximised state are remembered between runs in `window-state.json` in the user data folder (`%APPDATA%\JuryFlow\`); a position that is no longer on any display (an unplugged monitor) is forgotten and the window opens at its default size. The window title and the menu say "JuryFlow". The test drivers (`JURYFLOW_SMOKE`, `JURYFLOW_E2E`) always start from the default size, skip the fade and never write the file. The logic is in `src/window-state.cjs`, tested in `test/window-state.test.cjs`.

## Runtime configuration

The app reads a JSON file, so one build can point to local, staging or production servers without rebuilding.

```json
{
  "dataSource": "api",
  "apiBaseUrl": "https://juryflow.example.org",
  "requestTimeoutMs": 15000
}
```

Search order, later files override earlier ones; a missing file is fine, invalid values are ignored with a warning in the console:

1. `juryflow.config.json` next to the executable (`JuryFlow.exe`)
2. `juryflow.config.json` in the user data folder: `%APPDATA%\JuryFlow\` on Windows
3. the file named by the `JURYFLOW_CONFIG` environment variable

Defaults without a file: `dataSource: "api"`, `apiBaseUrl: "http://localhost:8080"`. An installation under `Program Files` is not writable for normal users, so for per-user settings use the user data folder. See `juryflow.config.example.json`.

The Content-Security-Policy is built from `apiBaseUrl` on each launch.

## Security

- `contextIsolation` on, `nodeIntegration` off, `sandbox` on, `webSecurity` on, `<webview>` blocked, all permission requests denied.
- Strict CSP on every response of `app://juryflow`: only the app itself and the configured API origin; no `unsafe-inline`, no `unsafe-eval`, no remote content. Inline scripts that the Next.js export contains are allowed by hash only.
- The window never leaves the app: navigation to other URLs is cancelled, and `http(s)` / `mailto` links open in the system browser (other schemes are dropped).
- The preload exposes only `window.juryflow = { appVersion, config, saveFile }`: the first two read-only, `saveFile(name, bytes)` asks the main process to show the native **Save As** dialog and write the file (used for `minutes.pdf` and deliverable downloads). The main process only accepts it from the app origin, cleans the file name and limits the size.
- Limit of the strict CSP: no `blob:` workers, so the `.xlsx` preview of the **mock** data source cannot parse Excel in the desktop app (CSV works). The API mode is not affected: the server parses the file.

## Build the Windows installer

```bash
cd desktop
npm install
npm run dist:win            # builds the client, then dist/JuryFlow-Setup-1.1.0-x64.exe (NSIS, x64)
```

The product is called **JuryFlow**, version **1.1.0** (`client/package.json` and `desktop/package.json`; change both for a new release). The installer lets the user choose the folder and installs per user. The client export is packaged as `resources/client`. The test drivers (`src/smoke.cjs`, `src/e2e.cjs`) are left out of the package and never run from a packaged app.

**The installer is not code-signed.** Windows SmartScreen will warn ("Windows protected your PC": More info, Run anyway) and the publisher shows as unknown. Add a certificate in `electron-builder.yml` / CI secrets when one is available.

**Icon.** `build/icon.svg` is the original artwork (three jury members converging on one decision); `build/icon.ico` (16 to 256 px) and `build/icon.png` (512 px) are rendered from it with `node scripts/make-icon.cjs` (uses the Chromium that Playwright installed for the client). No third-party logo is used.

Building the Windows installer on macOS works with `electron-builder` alone (no Wine); running the result still needs a Windows machine, and this installer has not been run on Windows.

### In CI

`.github/workflows/desktop-windows.yml` runs on `windows-latest` for manual runs (`workflow_dispatch`) and `v*` tags: it builds the client export, runs the shell's tests, builds the installer and uploads `JuryFlow-Setup-windows-x64` as an artifact.
