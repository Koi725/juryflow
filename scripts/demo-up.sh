#!/usr/bin/env bash
# Start the JuryFlow backend with the demo profile (PostgreSQL + server from the root docker-compose.yml) for a demo.
#
#   ./scripts/demo-up.sh                         generate a demo password on the first start, then reuse it
#   DEMO_PASSWORD='my-long-password' ./scripts/demo-up.sh
#
# The demo settings live in .demo/env (gitignored, created with random database credentials). The repository's .env is
# never read, created or changed. The demo data is seeded once, when the database is empty; to start from fresh demo data
# run ./scripts/demo-down.sh --reset.
#
# Environment (all optional):
#   DEMO_PASSWORD         shared password of the demo accounts (at least 8 characters; first start only)
#   SERVER_PORT           API port (default 8080, which the desktop app uses by default)
#   POSTGRES_PORT         PostgreSQL port on 127.0.0.1 (default 55436)
#   COMPOSE_PROJECT_NAME  compose project (default juryflow-demo)
#   DEMO_STATE_DIR        where the env file is kept (default .demo)
set -euo pipefail
cd "$(dirname "$0")/.."

export COMPOSE_PROJECT_NAME="${COMPOSE_PROJECT_NAME:-juryflow-demo}"
STATE_DIR="${DEMO_STATE_DIR:-.demo}"
ENV_FILE="$STATE_DIR/env"
WAIT_SECONDS="${DEMO_WAIT_SECONDS:-240}"

random() { openssl rand -hex 12; }
value() { grep "^$1=" "$ENV_FILE" | head -n 1 | cut -d= -f2-; }

if ! docker info >/dev/null 2>&1; then
  echo "Docker is not running. Start Docker Desktop and try again." >&2
  exit 1
fi

if [ ! -f "$ENV_FILE" ]; then
  PASSWORD="${DEMO_PASSWORD:-$(openssl rand -base64 18 | tr -d '/+=' | cut -c1-16)}"
  if [ "${#PASSWORD}" -lt 8 ]; then
    echo "DEMO_PASSWORD must have at least 8 characters." >&2
    exit 1
  fi
  mkdir -p "$STATE_DIR"
  umask 077
  cat > "$ENV_FILE" <<ENVEOF
POSTGRES_DB=juryflow
POSTGRES_USER=juryflow
POSTGRES_PASSWORD=$(random)
POSTGRES_PORT=${POSTGRES_PORT:-55436}
SERVER_PORT=${SERVER_PORT:-8080}
SPRING_PROFILES_ACTIVE=demo
DEMO_PASSWORD=$PASSWORD
CORS_ALLOWED_ORIGINS=http://localhost:3000,app://juryflow
ENVEOF
elif [ -n "${DEMO_PASSWORD:-}" ] && [ "$DEMO_PASSWORD" != "$(value DEMO_PASSWORD)" ]; then
  echo "The demo data already exists with another password. Run ./scripts/demo-down.sh --reset first to start over with the new one." >&2
  exit 1
fi

PORT="$(value SERVER_PORT)"
docker compose --env-file "$ENV_FILE" up --build -d

echo "Waiting for http://localhost:$PORT/api/health (up to ${WAIT_SECONDS}s)..."
waited=0
until curl -fsS "http://localhost:$PORT/api/health" >/dev/null 2>&1; do
  if [ "$waited" -ge "$WAIT_SECONDS" ]; then
    echo "The server did not become healthy. Logs: docker compose --env-file $ENV_FILE logs server" >&2
    exit 1
  fi
  sleep 3
  waited=$((waited + 3))
done

# The demo data is seeded right after the server starts; wait until that is logged so the accounts work.
until docker compose --env-file "$ENV_FILE" logs server 2>/dev/null | grep -qE "Seeded demo data|Demo data already present"; do
  if [ "$waited" -ge "$WAIT_SECONDS" ]; then
    echo "The demo data was not seeded in time. Logs: docker compose --env-file $ENV_FILE logs server" >&2
    exit 1
  fi
  sleep 2
  waited=$((waited + 2))
done

cat <<EOF

JuryFlow demo backend is up: http://localhost:$PORT   ($(curl -fsS "http://localhost:$PORT/api/health"))

Demo accounts (all with the same password)
  password:    $(value DEMO_PASSWORD)
  admin:       marta                        (professor with administrator rights)
  professors:  carlos (supervisor of the project in progress), rui, sofia
  students:    ana, bruno, carla, diogo, eva, filipe, gina, hugo

Open the desktop app (it connects to http://localhost:8080 by default) or run the client:
  cd client && npm run dev:api        # http://localhost:3000
Walk-through: docs/demo-guide.md
Stop:         ./scripts/demo-down.sh            (keeps the data)
Start over:   ./scripts/demo-down.sh --reset    (deletes the demo data; the next start seeds it again)
EOF
