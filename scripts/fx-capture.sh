#!/usr/bin/env bash
# Screenshots of every JavaFX screen (1440 x 900 PNG) into client-fx/screenshots/NN-<screen>.png.
# Starts the throwaway demo server of scripts/fx-e2e.sh, runs the lifecycle e2e first (so that projects exist in many
# states), signs in as a student (ana), a professor (carlos) and an administrator (marta), walks every Screen, and cleans up.
#
#   scripts/fx-capture.sh            full run
#   SKIP_LIFECYCLE=1 scripts/fx-capture.sh   only the screens (demo data as seeded)
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"
PORT="${E2E_PORT:-8091}"
STATE_DIR="${TMPDIR:-/tmp}/juryflow-fx-e2e"; STATE_DIR="${STATE_DIR%/}"

trap '"$ROOT/scripts/fx-e2e.sh" down' EXIT
"$ROOT/scripts/fx-e2e.sh" down
"$ROOT/scripts/fx-e2e.sh" up
value() { grep "^$1=" "$STATE_DIR/env" | head -n 1 | cut -d= -f2-; }
DEMO_PASSWORD="$(value DEMO_PASSWORD)"

cd "$ROOT/client-fx"
if [ -z "${SKIP_LIFECYCLE:-}" ]; then
  echo "== lifecycle (puts projects in many states)"
  ./mvnw -B -q test -Dtest=LifecycleE2ETest -De2e.baseUrl="http://localhost:$PORT" -De2e.demoPassword="$DEMO_PASSWORD" \
    -De2e.adminUser=e2e-admin -De2e.adminPassword="$(value ADMIN_PASSWORD)" -De2e.stateFile="$STATE_DIR/lifecycle.properties"
fi
echo "== capturing screens"
rm -f screenshots/*.png
./mvnw -B test -Dtest=ScreenCaptureTest -Dcapture.baseUrl="http://localhost:$PORT" -Dcapture.password="$DEMO_PASSWORD" \
  -Dcapture.out=screenshots -Dcapture.stateFile="$STATE_DIR/lifecycle.properties" | grep -E "CAPTURED|Tests run|BUILD|ERROR" || true
ls screenshots
