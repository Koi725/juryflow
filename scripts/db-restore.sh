#!/usr/bin/env bash
# Restore a dump made by db-dump.sh into the running compose "db" service. THIS REPLACES THE CURRENT DATA.
# The server is stopped during the restore and started again afterwards.
#
#   ./scripts/db-restore.sh path/to/juryflow-20260101T120000Z.sql
#   COMPOSE_FILE=deploy/docker-compose.prod.yml ENV_FILE=deploy/.env.prod ./scripts/db-restore.sh dump.sql
#
# Environment: COMPOSE_FILE, ENV_FILE, COMPOSE_PROJECT_NAME as in db-dump.sh.
# Set JURYFLOW_RESTORE_CONFIRM=<database name> to skip the prompt in automation.
set -euo pipefail
cd "$(dirname "$0")/.."

COMPOSE_FILE="${COMPOSE_FILE:-docker-compose.yml}"
ENV_FILE="${ENV_FILE:-.env}"

if [ $# -ne 1 ] || [ ! -f "$1" ]; then
  echo "Usage: $0 <dump.sql>" >&2
  exit 1
fi
DUMP="$1"
if [ ! -f "$ENV_FILE" ]; then
  echo "Missing env file: $ENV_FILE (set ENV_FILE=...)" >&2
  exit 1
fi

compose() { docker compose -f "$COMPOSE_FILE" --env-file "$ENV_FILE" "$@"; }

if [ -z "$(compose ps --status running --quiet db)" ]; then
  echo "The db service is not running (compose file: $COMPOSE_FILE). Start it first." >&2
  exit 1
fi

DB_NAME="$(compose exec -T db sh -c 'printf %s "$POSTGRES_DB"' </dev/null)"

echo "About to restore: $DUMP"
echo "Into database:    $DB_NAME   (compose file: $COMPOSE_FILE)"
echo "All current data in this database will be REPLACED. Make a fresh dump first if you may need it."
if [ "${JURYFLOW_RESTORE_CONFIRM:-}" != "$DB_NAME" ]; then
  printf 'Type the database name (%s) to continue: ' "$DB_NAME"
  read -r ANSWER || ANSWER=""
  if [ "$ANSWER" != "$DB_NAME" ]; then
    echo "Cancelled. Nothing was changed."
    exit 1
  fi
fi

SERVER_WAS_RUNNING=""
if [ -n "$(compose ps --status running --quiet server)" ]; then
  SERVER_WAS_RUNNING=1
  echo "Stopping the server..."
  compose stop server >/dev/null 2>&1
fi

echo "Restoring..."
# One transaction: a broken dump leaves the current data untouched.
if compose exec -T db sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1 --single-transaction -q' < "$DUMP" >/dev/null; then
  echo "Restore finished."
  STATUS=0
else
  echo "Restore FAILED; the database was left unchanged (single transaction)." >&2
  STATUS=1
fi

if [ -n "$SERVER_WAS_RUNNING" ]; then
  echo "Starting the server..."
  compose start server >/dev/null 2>&1
fi
exit "$STATUS"
