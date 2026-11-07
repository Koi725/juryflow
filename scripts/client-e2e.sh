#!/usr/bin/env bash
# End-to-end test of the client against the real backend, through a real browser:
#   student proposal -> professor approval -> deliverables -> defence -> session -> grading -> minutes PDF -> closed.
#
#   scripts/client-e2e.sh          start the backend, build the client, run the browser test, tear everything down
#   scripts/client-e2e.sh up       start only the backend (compose project "juryflow-e2e-client")
#   scripts/client-e2e.sh run      build + serve the client and run the browser test against a running backend
#   scripts/client-e2e.sh desktop  run the Electron app against a running backend (login + one screen through app://juryflow)
#   scripts/client-e2e.sh capture  take the final screenshots of every screen (api mode, demo backend) into client/screenshots/final/
#   scripts/client-e2e.sh down     stop and remove the backend, its volume and the throwaway env file
#
# The backend runs with the "demo" profile (the root docker-compose.yml passes SPRING_PROFILES_ACTIVE, DEMO_PASSWORD and
# CORS_ALLOWED_ORIGINS through). Everything is throwaway: the env file is created in the temp folder with random passwords,
# and the repository's .env is never read, created or changed.
#
# BACKEND_DIR (default: this repository) is the folder whose docker-compose.yml and server/ are started: set it to another
# checkout to test the client against a backend branch that is not merged here yet.
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"
BACKEND_DIR="$(cd "${BACKEND_DIR:-$ROOT}" && pwd)"

export COMPOSE_PROJECT_NAME=juryflow-e2e-client
SERVER_PORT="${SERVER_PORT:-8080}"
CLIENT_PORT="${CLIENT_PORT:-3000}"
POSTGRES_PORT="${POSTGRES_PORT:-55435}"   # not 5432: another PostgreSQL often owns it
STATE_DIR="${TMPDIR:-/tmp}/juryflow-e2e-client"
ENV_FILE="$STATE_DIR/env"
SERVE_PID_FILE="$STATE_DIR/serve.pid"
COMPOSE=(docker compose --env-file "$ENV_FILE" -f "$BACKEND_DIR/docker-compose.yml")

random() { openssl rand -hex 12; }

write_env() {
  mkdir -p "$STATE_DIR"
  [ -f "$ENV_FILE" ] && return
  umask 077
  cat > "$ENV_FILE" <<ENVEOF
POSTGRES_DB=juryflow
POSTGRES_USER=juryflow
POSTGRES_PASSWORD=$(random)
POSTGRES_PORT=$POSTGRES_PORT
SERVER_PORT=$SERVER_PORT
ADMIN_USERNAME=e2e-admin
ADMIN_PASSWORD=$(random)
ADMIN_EMAIL=e2e-admin@juryflow.local
ADMIN_FULL_NAME=E2E Admin
SPRING_PROFILES_ACTIVE=demo
DEMO_PASSWORD=$(random)
CORS_ALLOWED_ORIGINS=http://localhost:$CLIENT_PORT,app://juryflow
ENVEOF
}

value() { grep "^$1=" "$ENV_FILE" | cut -d= -f2-; }

stop_client() {
  if [ -f "$SERVE_PID_FILE" ]; then
    kill "$(cat "$SERVE_PID_FILE")" 2>/dev/null || true
    rm -f "$SERVE_PID_FILE"
  fi
  pkill -f "serve out -l $CLIENT_PORT" 2>/dev/null || true
}

down() {
  stop_client
  if [ -f "$ENV_FILE" ]; then
    "${COMPOSE[@]}" down -v --remove-orphans >/dev/null 2>&1 || true
  fi
  rm -rf "$STATE_DIR"
}

up() {
  write_env
  echo "== starting the backend from $BACKEND_DIR (compose project $COMPOSE_PROJECT_NAME, demo profile)"
  "${COMPOSE[@]}" up --build -d
  echo "== waiting for the server on :$SERVER_PORT"
  local code=""
  for _ in $(seq 1 120); do
    code="$(curl -s -o /dev/null -w '%{http_code}' "http://localhost:$SERVER_PORT/api/me" || true)"
    [ "$code" = "401" ] && break
    sleep 2
  done
  [ "$code" = "401" ] || { "${COMPOSE[@]}" logs server | tail -40; echo "server did not start" >&2; return 1; }
  echo "== server is up"
}

build_and_serve_client() {
  cd "$ROOT/client"
  [ -d node_modules ] || npm ci
  npx playwright install chromium >/dev/null
  echo "== building the client (DATA_SOURCE=api, API $SERVER_PORT)"
  NEXT_PUBLIC_DATA_SOURCE=api NEXT_PUBLIC_API_URL="http://localhost:$SERVER_PORT" npx next build >"$STATE_DIR/client-build.log" 2>&1 \
    || { tail -30 "$STATE_DIR/client-build.log"; return 1; }
  serve_client
}

serve_client() {
  cd "$ROOT/client"
  echo "== serving the static export on :$CLIENT_PORT"
  stop_client
  npx serve out -l "$CLIENT_PORT" --no-clipboard >"$STATE_DIR/serve.log" 2>&1 &
  echo $! > "$SERVE_PID_FILE"
  for _ in $(seq 1 30); do
    curl -s -o /dev/null "http://localhost:$CLIENT_PORT/login/" && break
    sleep 1
  done
}

run_browser() {
  [ -f "$ENV_FILE" ] || { echo "the backend is not running: use '$0 up' first" >&2; return 1; }
  build_and_serve_client
  echo "== running the browser test"
  cd "$ROOT/client"
  BASE_URL="http://localhost:$CLIENT_PORT" API_URL="http://localhost:$SERVER_PORT" \
    DEMO_PASSWORD="$(value DEMO_PASSWORD)" node scripts/e2e.mjs
}

capture_final() {
  [ -f "$ENV_FILE" ] || { echo "the backend is not running: use '$0 up' first" >&2; return 1; }
  build_and_serve_client
  cd "$ROOT/client"
  BASE_URL="http://localhost:$CLIENT_PORT" API_URL="http://localhost:$SERVER_PORT" DEMO_PASSWORD="$(value DEMO_PASSWORD)" node scripts/capture-final.mjs
}

run_desktop() {
  [ -f "$ENV_FILE" ] || { echo "the backend is not running: use '$0 up' first" >&2; return 1; }
  [ -d "$ROOT/client/out" ] || { echo "build the client first (run the browser test or 'npx next build' in client/)" >&2; return 1; }
  cd "$ROOT/desktop"
  [ -d node_modules ] || npm ci
  echo "== running the Electron app against the backend"
  API_URL="http://localhost:$SERVER_PORT" DEMO_PASSWORD="$(value DEMO_PASSWORD)" \
    JURYFLOW_E2E_USER=marta node scripts/e2e.cjs
}

case "${1:-all}" in
  up) up ;;
  run) run_browser ;;
  desktop) run_desktop ;;
  capture) capture_final ;;
  down) down ;;
  all)
    trap down EXIT
    up
    run_browser
    ;;
  *) echo "usage: $0 [all|up|run|desktop|capture|down]" >&2; exit 2 ;;
esac
