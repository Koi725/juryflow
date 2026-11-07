#!/usr/bin/env bash
# Real smoke test of the client against the real backend:
#  1. starts the server + PostgreSQL with docker compose (project "juryflow-smoke-client", throwaway env file),
#  2. starts the client dev server with DATA_SOURCE=api (the dev server proxies /api to the server),
#  3. drives the UI with Playwright and saves screenshots to client/screenshots/api-smoke/,
#  4. always tears everything down (containers, volumes, dev server, env file).
# It never reads, creates or changes the repository's .env.
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"

export COMPOSE_PROJECT_NAME=juryflow-smoke-client
SERVER_PORT="${SERVER_PORT:-8080}"
CLIENT_PORT="${CLIENT_PORT:-3000}"
POSTGRES_PORT="${POSTGRES_PORT:-55434}"   # not 5432: another PostgreSQL often owns it

ENV_FILE="$(mktemp -t juryflow-smoke-env.XXXXXX)"
random() { openssl rand -hex 12; }
ADMIN_USERNAME="smoke-admin"
ADMIN_PASSWORD="$(random)"
cat > "$ENV_FILE" <<ENVEOF
POSTGRES_DB=juryflow
POSTGRES_USER=juryflow
POSTGRES_PASSWORD=$(random)
POSTGRES_PORT=$POSTGRES_PORT
SERVER_PORT=$SERVER_PORT
ADMIN_USERNAME=$ADMIN_USERNAME
ADMIN_PASSWORD=$ADMIN_PASSWORD
ADMIN_EMAIL=smoke-admin@juryflow.local
ADMIN_FULL_NAME=Smoke Admin
ENVEOF

CLIENT_PID=""
cleanup() {
  [ -n "$CLIENT_PID" ] && kill "$CLIENT_PID" 2>/dev/null || true
  pkill -f "next dev --port $CLIENT_PORT" 2>/dev/null || true
  docker compose --env-file "$ENV_FILE" -f "$ROOT/docker-compose.yml" down -v --remove-orphans >/dev/null 2>&1 || true
  rm -f "$ENV_FILE"
}
trap cleanup EXIT

echo "== starting the backend (compose project $COMPOSE_PROJECT_NAME)"
docker compose --env-file "$ENV_FILE" -f "$ROOT/docker-compose.yml" up --build -d

echo "== waiting for the server on :$SERVER_PORT"
for _ in $(seq 1 90); do
  code="$(curl -s -o /dev/null -w '%{http_code}' "http://localhost:$SERVER_PORT/api/me" || true)"
  [ "$code" = "401" ] && break
  sleep 2
done
[ "$code" = "401" ] || { docker compose --env-file "$ENV_FILE" -f "$ROOT/docker-compose.yml" logs server | tail -30; echo "server did not start" >&2; exit 1; }

echo "== starting the client dev server on :$CLIENT_PORT (DATA_SOURCE=api)"
cd "$ROOT/client"
[ -d node_modules ] || npm ci
npx playwright install chromium >/dev/null
API_PROXY_TARGET="http://localhost:$SERVER_PORT" NEXT_PUBLIC_DATA_SOURCE=api npx next dev --port "$CLIENT_PORT" >/tmp/juryflow-smoke-client-dev.log 2>&1 &
CLIENT_PID=$!
for _ in $(seq 1 60); do
  curl -s -o /dev/null "http://localhost:$CLIENT_PORT/login/" && break
  sleep 1
done

echo "== running the browser smoke test"
BASE_URL="http://localhost:$CLIENT_PORT" ADMIN_USERNAME="$ADMIN_USERNAME" ADMIN_PASSWORD="$ADMIN_PASSWORD" node scripts/api-smoke.mjs
