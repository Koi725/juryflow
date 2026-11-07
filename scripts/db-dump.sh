#!/usr/bin/env bash
# Dump the JuryFlow database from the running compose "db" service to a timestamped .sql file.
# Use it for backups and for the final delivery. The file holds personal data and password hashes: keep it private.
#
#   ./scripts/db-dump.sh                      # dev stack (docker-compose.yml, .env)
#   COMPOSE_FILE=deploy/docker-compose.prod.yml ENV_FILE=deploy/.env.prod ./scripts/db-dump.sh
#
# Environment:
#   COMPOSE_FILE  compose file (default: docker-compose.yml)
#   ENV_FILE      env file passed to compose (default: .env)
#   BACKUP_DIR    where the file goes (default: ~/juryflow-backups, outside the repository)
#   COMPOSE_PROJECT_NAME  compose project, if it is not the default one
set -euo pipefail
cd "$(dirname "$0")/.."

COMPOSE_FILE="${COMPOSE_FILE:-docker-compose.yml}"
ENV_FILE="${ENV_FILE:-.env}"
BACKUP_DIR="${BACKUP_DIR:-$HOME/juryflow-backups}"

if [ ! -f "$ENV_FILE" ]; then
  echo "Missing env file: $ENV_FILE (set ENV_FILE=...)" >&2
  exit 1
fi

compose() { docker compose -f "$COMPOSE_FILE" --env-file "$ENV_FILE" "$@"; }

if [ -z "$(compose ps --status running --quiet db)" ]; then
  echo "The db service is not running (compose file: $COMPOSE_FILE)." >&2
  exit 1
fi

umask 077
mkdir -p "$BACKUP_DIR"
OUT="$BACKUP_DIR/juryflow-$(date -u +%Y%m%dT%H%M%SZ).sql"

# --clean --if-exists makes the file restorable over an existing database. Credentials come from the container.
if ! compose exec -T db sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" --no-owner --no-privileges --clean --if-exists' </dev/null > "$OUT"; then
  rm -f "$OUT"
  echo "pg_dump failed; no file written." >&2
  exit 1
fi

if ! tail -n 5 "$OUT" | grep -q "PostgreSQL database dump complete"; then
  rm -f "$OUT"
  echo "The dump looks incomplete; no file written." >&2
  exit 1
fi

echo "Dump written: $OUT ($(wc -c < "$OUT" | tr -d ' ') bytes)"
