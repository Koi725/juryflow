#!/usr/bin/env bash
# Start the JuryFlow server without Docker (macOS / Linux).
#
#   ./start-server.sh [path/to/juryflow-server.jar]
#
# Needs Java 21 (JAVA_HOME or PATH) and a PostgreSQL database (docs/deployment.md, "Without Docker").
# Settings come from the environment and, if it exists, from "server.env" next to this script (or the file in
# JURYFLOW_ENV_FILE). Variables already set in the environment win over the file. Jar: the argument, else
# juryflow-server.jar next to this script, else server/target/juryflow-server.jar in the repository.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"

env_file="${JURYFLOW_ENV_FILE:-$here/server.env}"
if [ -f "$env_file" ]; then
  while IFS= read -r line || [ -n "$line" ]; do
    line="${line%$'\r'}"
    case "$line" in ''|\#*) continue ;; esac
    key="${line%%=*}"; value="${line#*=}"
    if [[ ! "$key" =~ ^[A-Za-z_][A-Za-z0-9_]*$ ]]; then echo "Ignoring line in $env_file: $line" >&2; continue; fi
    # keep variables that are already set in the environment
    if [ -z "${!key+x}" ]; then export "$key=$value"; fi
  done < "$env_file"
  echo "Settings read from $env_file"
fi

jar="${1:-}"
if [ -z "$jar" ]; then
  for candidate in "$here/juryflow-server.jar" "$here/../server/target/juryflow-server.jar"; do
    [ -f "$candidate" ] && { jar="$candidate"; break; }
  done
fi
[ -n "$jar" ] && [ -f "$jar" ] || { echo "juryflow-server.jar not found. Pass its path, or build it: (cd server && ./mvnw package -DskipTests)" >&2; exit 1; }

if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
  java_bin="$JAVA_HOME/bin/java"
elif command -v java >/dev/null 2>&1; then
  java_bin="$(command -v java)"
else
  echo "Java 21 not found. Install it or set JAVA_HOME." >&2; exit 1
fi

echo "Starting $jar on port ${SERVER_PORT:-8080} (database ${DB_URL:-jdbc:postgresql://localhost:5432/juryflow})"
exec "$java_bin" ${JAVA_OPTS:-} -jar "$jar"
