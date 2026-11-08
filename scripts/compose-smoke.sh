#!/usr/bin/env bash
# Smoke test of the root docker-compose.yml with the demo profile, used by the compose-smoke job in CI:
#   1. start PostgreSQL + server (demo-up.sh, throwaway env file and compose project "juryflow-smoke"),
#   2. GET /api/health, and log in as a demo user,
#   3. dump the database (db-dump.sh),
#   4. delete the database volume, start only a fresh PostgreSQL, restore the dump into it (db-restore.sh),
#   5. start the server again, check health and log in again (the restored data is what answers),
#   6. always remove containers, volumes and the env file.
# The repository's .env is never read or changed. Needs Docker, curl and openssl.
#
# Environment (optional): SERVER_PORT (default 8080), POSTGRES_PORT (default 55436), COMPOSE_PROJECT_NAME (default juryflow-smoke).
set -euo pipefail
cd "$(dirname "$0")/.."

export COMPOSE_PROJECT_NAME="${COMPOSE_PROJECT_NAME:-juryflow-smoke}"
WORK="$(mktemp -d "${TMPDIR:-/tmp}/juryflow-compose-smoke.XXXXXX")"
export DEMO_STATE_DIR="$WORK/demo"
export DEMO_PASSWORD="${DEMO_PASSWORD:-$(openssl rand -base64 18 | tr -d '/+=' | cut -c1-16)}"
ENV_FILE="$DEMO_STATE_DIR/env"
PORT="${SERVER_PORT:-8080}"
export SERVER_PORT="$PORT"
compose() { docker compose --env-file "$ENV_FILE" "$@"; }

cleanup() {
  ./scripts/demo-down.sh --reset >/dev/null 2>&1 || true
  rm -rf "$WORK"
}
trap cleanup EXIT

step() { printf '\n== %s\n' "$*"; }
fail() { echo "FAILED: $*" >&2; exit 1; }

wait_for_health() {
  local waited=0
  until curl -fsS "http://localhost:$PORT/api/health" 2>/dev/null | grep -q '"status":"UP"'; do
    [ "$waited" -ge 180 ] && fail "the server did not become healthy"
    sleep 3
    waited=$((waited + 3))
  done
  curl -fsS "http://localhost:$PORT/api/health"; echo
}

login_as() {
  local response
  response="$(curl -sS -X POST "http://localhost:$PORT/api/auth/login" -H 'Content-Type: application/json' \
    -d "{\"username\":\"$1\",\"password\":\"$DEMO_PASSWORD\"}")"
  echo "$response" | grep -q '"token"' || fail "login as $1 did not return a token"
  echo "$response" | grep -q "\"username\":\"$1\"" || fail "login as $1 returned another user"
  echo "login as $1: ok"
}

step "start the stack with the demo profile"
./scripts/demo-up.sh >/dev/null
wait_for_health
login_as ana
login_as marta

step "dump the database"
COMPOSE_FILE=docker-compose.yml ENV_FILE="$ENV_FILE" BACKUP_DIR="$WORK/dump" ./scripts/db-dump.sh
DUMP="$(ls "$WORK"/dump/juryflow-*.sql)"
grep -q "CREATE TABLE" "$DUMP" || fail "the dump has no schema"

step "delete the volume and restore into a fresh database"
compose down --volumes --remove-orphans >/dev/null 2>&1
compose up -d --wait db
if curl -fsS "http://localhost:$PORT/api/health" >/dev/null 2>&1; then fail "the server is still answering after the volume was deleted"; fi
COMPOSE_FILE=docker-compose.yml ENV_FILE="$ENV_FILE" JURYFLOW_RESTORE_CONFIRM=juryflow ./scripts/db-restore.sh "$DUMP" </dev/null
compose up -d server

step "health and login after the restore"
wait_for_health
login_as ana
login_as marta

echo
echo "compose smoke test passed"
