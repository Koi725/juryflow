#!/usr/bin/env bash
# Open the JavaFX app against the demo backend started by ./scripts/demo-up.sh (remote mode).
#
#   ./scripts/demo-app.sh
#
# Reads the server port from .demo/env, writes .demo/juryflow.properties (mode=remote) and runs the client with Maven.
# Needs JDK 21 (JAVA_HOME, or Homebrew's openjdk@21). Closing the window ends the script; the backend keeps running.
set -euo pipefail
cd "$(dirname "$0")/.."
STATE_DIR="${DEMO_STATE_DIR:-.demo}"
ENV_FILE="$STATE_DIR/env"

if [ ! -f "$ENV_FILE" ]; then
  echo "No demo backend settings in $ENV_FILE. Start it first: ./scripts/demo-up.sh" >&2
  exit 1
fi
PORT="$(grep '^SERVER_PORT=' "$ENV_FILE" | cut -d= -f2-)"
URL="http://localhost:${PORT:-8080}"
if ! curl -fsS "$URL/api/health" >/dev/null 2>&1; then
  echo "The demo backend does not answer on $URL. Start it with ./scripts/demo-up.sh" >&2
  exit 1
fi

if [ -z "${JAVA_HOME:-}" ] && [ -d /opt/homebrew/opt/openjdk@21 ]; then
  export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
fi

CONFIG="$PWD/$STATE_DIR/juryflow.properties"
printf 'mode=remote\nserver.url=%s\n' "$URL" > "$CONFIG"
echo "Opening JuryFlow against $URL"
cd client-fx
JURYFLOW_CONFIG="$CONFIG" ./mvnw -q -B javafx:run
