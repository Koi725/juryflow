#!/usr/bin/env bash
# Build the client (with the dev-only pages enabled) and save a PNG of every screen to
# client/screenshots/ (Playwright, Chromium). The production build does not include the dev pages.
set -euo pipefail
cd "$(dirname "$0")/../client"

PORT="${PORT:-4174}"

[ -d node_modules ] || npm ci
npx playwright install chromium
NEXT_PUBLIC_DEV_PAGES=true npm run build

# Serve the static export in the background and always stop it on exit.
npx serve out -l "$PORT" >/dev/null 2>&1 &
SERVER_PID=$!
trap 'kill "$SERVER_PID" 2>/dev/null || true; rm -rf out' EXIT

for _ in $(seq 1 30); do
  curl -s -o /dev/null "http://localhost:$PORT/" && break
  sleep 1
done

BASE_URL="http://localhost:$PORT" node scripts/capture.mjs
