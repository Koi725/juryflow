#!/usr/bin/env bash
# Build the delivery package into delivery/ (gitignored). Two archives, because upload forms often have size limits:
#
#   delivery/juryflow-product-<version>.zip    source ZIP, database dump (schema + demo data), EVALUATORS.md, SHA256SUMS
#   delivery/juryflow-installer-<version>.zip  the Windows installer, EVALUATORS.md, SHA256SUMS
#   delivery/SHA256SUMS                        checksums of the two archives
#
# Steps: the source is `git archive HEAD` (no node_modules, no build output, nothing uncommitted); the database dump comes
# from a throwaway demo stack (compose project "juryflow-delivery", started with demo-up.sh and removed afterwards, with
# its own env file: the repository's .env is never read or changed); the installer is `npm run dist:win` in desktop/.
#
#   ./scripts/package-delivery.sh
#
# Needs: Docker, git, zip, node and npm. Environment (optional):
#   DEMO_PASSWORD  password of the demo accounts in the dump (default: generated, written into EVALUATORS.md)
#   ALLOW_DIRTY=1  package even though the working tree has uncommitted changes (they are NOT in the source ZIP)
#   SKIP_INSTALLER=1  leave the installer archive out
#   SERVER_PORT, POSTGRES_PORT  ports of the throwaway stack (defaults 8080 and 55436)
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"

for tool in git zip docker node npm openssl; do
  command -v "$tool" >/dev/null 2>&1 || { echo "Missing tool: $tool" >&2; exit 1; }
done

if [ -n "$(git status --porcelain)" ] && [ "${ALLOW_DIRTY:-}" != "1" ]; then
  echo "The working tree has uncommitted changes and the source ZIP is built from HEAD. Commit first, or run with ALLOW_DIRTY=1." >&2
  exit 1
fi

sha256() { if command -v sha256sum >/dev/null 2>&1; then sha256sum "$@"; else shasum -a 256 "$@"; fi; }

VERSION="$(sed -n 's/^  "version": "\(.*\)",$/\1/p' desktop/package.json | head -n 1)"
OUT="$ROOT/delivery"
WORK="$(mktemp -d "${TMPDIR:-/tmp}/juryflow-delivery.XXXXXX")"
DEMO_PASSWORD="${DEMO_PASSWORD:-$(openssl rand -base64 18 | tr -d '/+=' | cut -c1-16)}"
export COMPOSE_PROJECT_NAME=juryflow-delivery
export DEMO_STATE_DIR="$WORK/demo"
DIST_EXISTED=""
[ -d desktop/dist ] && DIST_EXISTED=1

cleanup() {
  ./scripts/demo-down.sh --reset >/dev/null 2>&1 || true
  [ -z "$DIST_EXISTED" ] && rm -rf desktop/dist
  rm -rf "$WORK"
}
trap cleanup EXIT

rm -rf "$OUT"
mkdir -p "$OUT" "$WORK/product/database" "$WORK/installer"

echo "== source ZIP (git archive HEAD)"
git archive --format=zip --prefix="juryflow-$VERSION/" -o "$WORK/product/juryflow-source-$VERSION.zip" HEAD

echo "== database dump (schema + demo data)"
DEMO_PASSWORD="$DEMO_PASSWORD" ./scripts/demo-up.sh >/dev/null
COMPOSE_FILE=docker-compose.yml ENV_FILE="$DEMO_STATE_DIR/env" BACKUP_DIR="$WORK/dump" ./scripts/db-dump.sh
cp "$WORK"/dump/juryflow-*.sql "$WORK/product/database/juryflow-demo-database.sql"
./scripts/demo-down.sh --reset >/dev/null

echo "== EVALUATORS.md"
cat > "$WORK/EVALUATORS.md" <<EVALEOF
# JuryFlow $VERSION - notes for evaluators

JuryFlow manages university group projects from proposal to jury grading and closing. It has a server (Spring Boot, PostgreSQL) and a Windows desktop app. The demo data contains one course, one edition, professors, students and three projects at different steps.

## What is in the package

| File | Content |
| --- | --- |
| \`juryflow-product-$VERSION.zip\` | \`juryflow-source-$VERSION.zip\` (the source code), \`database/juryflow-demo-database.sql\` (schema and demo data), this file, \`SHA256SUMS\` |
| \`juryflow-installer-$VERSION.zip\` | \`JuryFlow-Setup-$VERSION-x64.exe\` (Windows installer, not code-signed), this file, \`SHA256SUMS\` |

Check the files with \`SHA256SUMS\` (\`sha256sum -c SHA256SUMS\` on Linux or macOS, \`Get-FileHash <file>\` on Windows).

## Prerequisites

- Windows 10 or 11 (64 bit) for the desktop app.
- Docker Desktop (with Docker Compose) to run the server and the database. Nothing else is needed: Java and PostgreSQL run inside the containers.
- About 3 GB of free disk space and internet access for the first build (the server image downloads its dependencies).
- Git Bash (comes with Git for Windows) or WSL for the helper scripts, or use the PowerShell commands below.

## 1. Start the backend

Unzip \`juryflow-source-$VERSION.zip\`, open a terminal in the \`juryflow-$VERSION\` folder and run:

\`\`\`bash
./scripts/demo-up.sh
\`\`\`

It builds and starts the server and PostgreSQL with the demo data, waits until the server is healthy and prints the demo accounts with a generated password. The first build takes a few minutes. The server listens on http://localhost:8080 (check: http://localhost:8080/api/health).

Without Bash (PowerShell), in the same folder:

\`\`\`powershell
Copy-Item .env.example .env
# edit .env: set POSTGRES_PASSWORD, SPRING_PROFILES_ACTIVE=demo and DEMO_PASSWORD (at least 8 characters)
docker compose up --build -d
\`\`\`

## 2. Install and configure the app

Unzip \`juryflow-installer-$VERSION.zip\` and run \`JuryFlow-Setup-$VERSION-x64.exe\`. Windows SmartScreen may warn because the installer is not code-signed: choose "More info", then "Run anyway". The installer lets you choose the folder and installs for the current user.

The app connects to \`http://localhost:8080\` by default, which is where step 1 puts the server, so no configuration is needed. To use another address, create \`%APPDATA%\\JuryFlow\\juryflow.config.json\`:

\`\`\`json
{ "dataSource": "api", "apiBaseUrl": "http://localhost:8080", "requestTimeoutMs": 15000 }
\`\`\`

Start JuryFlow from the Start menu. The top bar shows "Server connected" when the backend is reachable.

## 3. Demo accounts

All accounts share one password: the one printed by \`demo-up.sh\` (or the one you set in \`.env\`).

| Account | Role |
| --- | --- |
| \`marta\` | professor and administrator |
| \`carlos\`, \`rui\`, \`sofia\` | professors (carlos supervises the project in progress) |
| \`ana\`, \`bruno\`, \`carla\`, \`diogo\`, \`eva\`, \`filipe\`, \`gina\`, \`hugo\` | students |

A ten-minute walk-through is in \`docs/demo-guide.md\` inside the source ZIP.

## Restore the database from the dump (optional)

\`database/juryflow-demo-database.sql\` holds the schema and the demo data as they were when this package was built. Its accounts use the password **$DEMO_PASSWORD**. With a backend running (step 1, or \`docker compose up -d\` with a \`.env\`), in the source folder:

\`\`\`bash
./scripts/db-restore.sh path/to/juryflow-demo-database.sql    # asks you to type the database name; it replaces the current data
\`\`\`

## Reset the demo data

\`\`\`bash
./scripts/demo-down.sh --reset     # stops everything and deletes the demo data
./scripts/demo-up.sh               # starts again with fresh demo data and a new password
\`\`\`

\`./scripts/demo-down.sh\` alone stops the containers and keeps the data. With the PowerShell setup use \`docker compose down --volumes\`.

## Uninstall

Remove the app from "Apps and features" in Windows (the installer registers an uninstaller). Remove the backend with \`./scripts/demo-down.sh --reset\`.
EVALEOF
cp "$WORK/EVALUATORS.md" "$WORK/product/EVALUATORS.md"

if [ "${SKIP_INSTALLER:-}" != "1" ]; then
  echo "== Windows installer (npm run dist:win)"
  [ -d client/node_modules ] || (cd client && npm ci)
  [ -d desktop/node_modules ] || (cd desktop && npm ci)
  (cd desktop && npm run dist:win)
  cp "desktop/dist/JuryFlow-Setup-$VERSION-x64.exe" "$WORK/installer/"
  cp "$WORK/EVALUATORS.md" "$WORK/installer/EVALUATORS.md"
fi

echo "== archives and checksums"
for part in product installer; do
  [ -n "$(ls -A "$WORK/$part")" ] || continue
  (cd "$WORK/$part" && find . -type f ! -name SHA256SUMS | sed 's#^\./##' | sort | while read -r file; do sha256 "$file"; done > SHA256SUMS)
  (cd "$WORK/$part" && zip -q -r "$OUT/juryflow-$part-$VERSION.zip" .)
done
(cd "$OUT" && sha256 ./*.zip | sed 's# \./# #' > SHA256SUMS)

echo
echo "Delivery package in $OUT:"
ls -l "$OUT" | tail -n +2
echo
cat "$OUT/SHA256SUMS"
echo
echo "The source ZIP is built from HEAD ($(git rev-parse --short HEAD)); uncommitted changes are not in it."
