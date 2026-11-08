#!/usr/bin/env bash
# Stop the JuryFlow demo backend started by demo-up.sh.
#
#   ./scripts/demo-down.sh            stop and remove the containers; the demo data (database volume) is kept
#   ./scripts/demo-down.sh --reset    also delete the database volume and the demo settings (.demo/), so the next
#                                     ./scripts/demo-up.sh seeds fresh demo data with a new password
#
# Environment: COMPOSE_PROJECT_NAME and DEMO_STATE_DIR as in demo-up.sh.
set -euo pipefail
cd "$(dirname "$0")/.."

export COMPOSE_PROJECT_NAME="${COMPOSE_PROJECT_NAME:-juryflow-demo}"
STATE_DIR="${DEMO_STATE_DIR:-.demo}"
ENV_FILE="$STATE_DIR/env"

RESET=""
case "${1:-}" in
  "") ;;
  --reset) RESET=1 ;;
  *) echo "Usage: $0 [--reset]" >&2; exit 1 ;;
esac

if [ -f "$ENV_FILE" ]; then
  if [ -n "$RESET" ]; then
    docker compose --env-file "$ENV_FILE" down --volumes --remove-orphans
    rm -rf "$STATE_DIR"
    echo "Demo stopped and the demo data deleted. ./scripts/demo-up.sh starts again with fresh data."
  else
    docker compose --env-file "$ENV_FILE" down --remove-orphans
    echo "Demo stopped; the data is kept. ./scripts/demo-up.sh starts it again."
  fi
else
  echo "No demo settings found in $STATE_DIR (nothing was started by demo-up.sh)."
fi
