# Packaging the JavaFX client

Output: a standalone Windows installer (`JuryFlow-1.2.1.msi`) that contains the client, the server JAR and a Java runtime. PostgreSQL is the only thing the computer must provide (or the app connects to a server elsewhere).

| File | Purpose |
|---|---|
| `build-installer.ps1` | Windows: builds server and client, creates the runtime with `jlink`, runs `jpackage` (msi, exe or app-image) |
| `build-installer.sh` | macOS/Linux dry run: same inputs, `app-image` only (the msi needs Windows and WiX) |
| `modules.txt` | Modules of the jlink runtime (client and Spring Boot server) |
| `juryflow.properties` | Documented configuration shipped with the installer (default `mode=local`) |
| `smoke-launcher.properties` | Second launcher `JuryFlowSmoke` (console, argument `--smoke`) |
| `icon.ico`, `icon.png`, `icon.svg` | Application icon |

## Build

```powershell
.\client-fx\packaging\build-installer.ps1            # per-user msi into client-fx\target\installer\
.\client-fx\packaging\build-installer.ps1 -PerMachine # Program Files, needs admin
```

Needs JDK 21 and WiX Toolset 3.x on PATH (`choco install wixtoolset`). The runtime is made **without** `--strip-native-commands` because the app starts the server with `runtime\bin\java.exe`. The server JAR and `juryflow.properties` are added with `--app-content` (not `--input`, which would put the server JAR on the client class path), so they end up in the installation folder next to `JuryFlow.exe`.

Decision: msi, installed **per user** by default (`%LOCALAPPDATA%\JuryFlow`): no administrator prompt, silent install works from any account, and the user can edit `juryflow.properties`. The upgrade UUID is fixed, so a newer msi replaces an older one.

## Install, uninstall, silent

```powershell
msiexec /i JuryFlow-1.2.1.msi /qn /l*v install.log
msiexec /x JuryFlow-1.2.1.msi /qn /l*v uninstall.log
```

## Check an installation (`--smoke`)

`JuryFlowSmoke.exe` loads the configuration, starts the bundled server in local mode (or just contacts the server in remote mode), calls `/api/health`, stops the server and exits with 0 only when the status is UP:

```
SMOKE OK: http://127.0.0.1:8080/api/health -> UP version=1.2.1
```

`JURYFLOW_CONFIG=<file>` selects another properties file. The "Windows installer" workflow does exactly this on `windows-latest` (install, smoke test, uninstall, check the folder is gone).

## Configuration lookup

First existing file wins: `--config=<path>`, `JURYFLOW_CONFIG`, `juryflow.properties` in the installation folder, `%APPDATA%\JuryFlow\juryflow.properties`, built-in defaults (remote, `http://localhost:8080`). Note that the file shipped in the installation folder therefore takes precedence over the one in `%APPDATA%`: edit the installed file, or use `JURYFLOW_CONFIG`.

Server log: `%APPDATA%\JuryFlow\logs\server.log`.
