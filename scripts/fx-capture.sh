#!/usr/bin/env bash
# Screenshots of every JavaFX screen (1440 x 900 PNG) into client-fx/screenshots/NN-<screen>.png.
# Starts a fresh throwaway demo server (scripts/fx-e2e.sh up), signs in with the demo accounts and opens every screen on the
# seeded demo project that shows the right state (docs/demo-guide.md). No test data is created, so no e2e names appear.
# The server and the database are removed at the end.
#
#   scripts/fx-capture.sh
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"
PORT="${E2E_PORT:-8091}"
STATE_DIR="${TMPDIR:-/tmp}/juryflow-fx-e2e"; STATE_DIR="${STATE_DIR%/}"

export NO_BOOTSTRAP_ADMIN=1   # no throwaway admin: only the seeded demo accounts appear in the screenshots
trap '"$ROOT/scripts/fx-e2e.sh" down' EXIT
"$ROOT/scripts/fx-e2e.sh" down
"$ROOT/scripts/fx-e2e.sh" up
value() { grep "^$1=" "$STATE_DIR/env" | head -n 1 | cut -d= -f2-; }
DEMO_PASSWORD="$(value DEMO_PASSWORD)"

cd "$ROOT/client-fx"
echo "== capturing screens (seeded demo data only)"
rm -rf screenshots
./mvnw -B test -Dtest=ScreenCaptureTest -Dcapture.baseUrl="http://localhost:$PORT" -Dcapture.password="$DEMO_PASSWORD" \
  -Dcapture.out=screenshots | grep -E "CAPTURED|Tests run|BUILD|ERROR|problems" || true
ls screenshots
