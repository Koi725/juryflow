#!/usr/bin/env bash
# End-to-end run of the JavaFX client's service layer against the real server (demo profile), no UI:
#   admin enrols students -> forced password change -> proposal -> approval -> deliverables -> review -> defence
#   -> session -> grading by 3 jury members -> minutes (JSON + PDF) -> close -> the student's grade.
#
#   scripts/fx-e2e.sh          build the server jar, create a throwaway database, start the server, run the test, clean up
#   scripts/fx-e2e.sh keep     same, but leave the server and database running (use 'down' to remove them)
#   scripts/fx-e2e.sh up       start the server and database only (used by scripts/fx-capture.sh)
#   scripts/fx-e2e.sh down     stop the server and drop the database
#
# Needs a PostgreSQL server (psql, createdb on the PATH or PG_BIN) reachable with the current OS user, or set PGHOST/PGPORT/PGUSER.
# Set NO_BOOTSTRAP_ADMIN=1 to start without the throwaway admin (only the demo accounts exist; used by fx-capture.sh).
# Environment (all optional): E2E_PORT (8091), E2E_DB (juryflow_e2e), PG_BIN, JAVA_HOME.
# The repository's .env is never read or changed. Everything lives in a temp folder with random passwords.
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"

PORT="${E2E_PORT:-8091}"
DB="${E2E_DB:-juryflow_e2e}"
PG_BIN="${PG_BIN:-/opt/homebrew/opt/postgresql@16/bin}"
[ -d "$PG_BIN" ] && export PATH="$PG_BIN:$PATH"
STATE_DIR="${TMPDIR:-/tmp}/juryflow-fx-e2e"
STATE_DIR="${STATE_DIR%/}"
PID_FILE="$STATE_DIR/server.pid"
ENV_FILE="$STATE_DIR/env"
LOG_FILE="$STATE_DIR/server.log"
ROLE="juryflow_e2e"

random() { openssl rand -hex 12; }
value() { grep "^$1=" "$ENV_FILE" | head -n 1 | cut -d= -f2-; }

down() {
  if [ -f "$PID_FILE" ]; then
    kill "$(cat "$PID_FILE")" 2>/dev/null || true
    for _ in $(seq 1 20); do kill -0 "$(cat "$PID_FILE")" 2>/dev/null || break; sleep 0.5; done
    kill -9 "$(cat "$PID_FILE")" 2>/dev/null || true
  fi
  if command -v psql >/dev/null 2>&1; then
    psql -qd postgres -c "DROP DATABASE IF EXISTS \"$DB\" WITH (FORCE)" >/dev/null 2>&1 || true
    psql -qd postgres -c "DROP ROLE IF EXISTS \"$ROLE\"" >/dev/null 2>&1 || true
  fi
  rm -rf "$STATE_DIR"
}

up() {
  command -v psql >/dev/null 2>&1 || { echo "psql not found: install PostgreSQL or set PG_BIN" >&2; return 1; }
  if curl -s -o /dev/null "http://localhost:$PORT/api/health"; then
    echo "port $PORT is already in use" >&2; return 1
  fi
  mkdir -p "$STATE_DIR"
  umask 077
  local dbpass; dbpass="$(random)"
  cat > "$ENV_FILE" <<ENVEOF
DB_URL=jdbc:postgresql://${PGHOST:-localhost}:${PGPORT:-5432}/$DB
DB_USER=$ROLE
DB_PASSWORD=$dbpass
DEMO_PASSWORD=$(random)
ENVEOF
  if [ -z "${NO_BOOTSTRAP_ADMIN:-}" ]; then
    cat >> "$ENV_FILE" <<ADMINEOF
ADMIN_USERNAME=e2e-admin
ADMIN_PASSWORD=$(random)
ADMIN_EMAIL=e2e-admin@juryflow.local
ADMIN_FULL_NAME=E2E-Admin
ADMINEOF
  fi
  echo "== creating the throwaway database $DB"
  psql -qd postgres -c "DROP DATABASE IF EXISTS \"$DB\" WITH (FORCE)" >/dev/null
  psql -qd postgres -c "DROP ROLE IF EXISTS \"$ROLE\"" >/dev/null
  psql -qd postgres -c "CREATE ROLE \"$ROLE\" LOGIN PASSWORD '$dbpass'" >/dev/null
  psql -qd postgres -c "CREATE DATABASE \"$DB\" OWNER \"$ROLE\"" >/dev/null

  echo "== building the server jar"
  (cd "$ROOT/server" && ./mvnw -B -q -DskipTests package)
  local jar; jar="$(ls "$ROOT"/server/target/*.jar | grep -v original | head -n 1)"

  echo "== starting the server on :$PORT (demo profile)"
  (
    set -a; . "$ENV_FILE"; set +a
    SPRING_PROFILES_ACTIVE=demo SERVER_PORT="$PORT" exec java -jar "$jar" --server.port="$PORT" >"$LOG_FILE" 2>&1
  ) &
  echo $! > "$PID_FILE"
  for _ in $(seq 1 90); do
    if curl -s "http://localhost:$PORT/api/health" 2>/dev/null | grep -q '"UP"'; then
      # The demo seeder runs after the server reports UP: wait until it has finished.
      for _ in $(seq 1 120); do grep -q "Seeded demo data" "$LOG_FILE" && { echo "== server is up, demo data seeded"; return 0; }; sleep 1; done
      echo "== server is up (no 'Seeded demo data' line seen)"; return 0
    fi
    kill -0 "$(cat "$PID_FILE")" 2>/dev/null || break
    sleep 2
  done
  tail -40 "$LOG_FILE" >&2
  echo "the server did not start" >&2
  return 1
}

run_test() {
  echo "== running LifecycleE2ETest"
  (cd "$ROOT/client-fx" && ./mvnw -B test -Dtest=LifecycleE2ETest \
    -De2e.baseUrl="http://localhost:$PORT" -De2e.demoPassword="$(value DEMO_PASSWORD)" \
    -De2e.adminUser=e2e-admin -De2e.adminPassword="$(value ADMIN_PASSWORD)")
}

case "${1:-all}" in
  up) up ;;
  down) down ;;
  keep) down; up; run_test ;;
  all) trap down EXIT; down; up; run_test ;;
  *) echo "usage: $0 [all|keep|up|down]" >&2; exit 2 ;;
esac
