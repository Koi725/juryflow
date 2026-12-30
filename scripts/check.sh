#!/usr/bin/env bash
# Offline check used by leadcrew (gate "verify"): server unit tests + JavaFX client tests, headless.
# It needs no internet, no screen and no database:
#  - Maven runs offline against the shared package cache /Users/Shared/juryflow-m2 (filled once by hand);
#  - server integration tests (*IT) need Docker/Testcontainers, so they are skipped here (CI still runs them);
#  - client UI tests run headless (Monocle) and use local stub servers only.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SHARED=/Users/Shared/juryflow-m2
TMPDIR="${TMPDIR:-/tmp}"

# JDK 21: keep JAVA_HOME when set, otherwise use Homebrew's openjdk@21.
if [ -z "${JAVA_HOME:-}" ]; then
  for candidate in /opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home \
                   /usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home; do
    if [ -d "$candidate" ]; then export JAVA_HOME="$candidate"; break; fi
  done
fi
if [ -n "${JAVA_HOME:-}" ]; then export PATH="$JAVA_HOME/bin:$PATH"; fi

# The sandbox may not let us write the real home folder; JavaFX caches native libraries under user.home.
USER_HOME="${HOME:-$TMPDIR}"
if [ ! -w "$USER_HOME" ]; then USER_HOME="$TMPDIR"; fi
# preferIPv4Stack: Java on macOS opens IPv6 sockets by default, and 127.0.0.1 then becomes ::ffff:127.0.0.1,
# which the sandbox's "localhost" rule does not match. Plain IPv4 sockets let the tests' stub servers start.
export JAVA_TOOL_OPTIONS="-Duser.home=$USER_HOME -Djava.io.tmpdir=$TMPDIR -Djava.net.preferIPv4Stack=true"

# Mockito normally attaches its agent to the running JVM at test time; the sandbox blocks that, so we load it as a
# -javaagent up front instead (the way Mockito's own docs recommend). Uses the version Maven already downloaded.
MOCKITO_JAR="$(ls "$SHARED"/org/mockito/mockito-core/*/mockito-core-*.jar 2>/dev/null | grep -v -e sources -e javadoc | sort -V | tail -n 1 || true)"
if [ -n "$MOCKITO_JAR" ]; then
  export JAVA_TOOL_OPTIONS="$JAVA_TOOL_OPTIONS -javaagent:$MOCKITO_JAR"
fi

# The Maven wrapper takes its Maven 3.9 distribution from the shared folder instead of downloading it.
export MAVEN_USER_HOME="$SHARED"

MVN_ARGS=(-B -o verify
  -Dmaven.repo.local="$ROOT/.m2"
  -Dmaven.repo.local.tail="$SHARED"
  -Dmaven.repo.local.tail.ignoreAvailability=true)

echo "== server: unit tests (integration tests need Docker and are skipped here)"
(cd "$ROOT/server" && ./mvnw "${MVN_ARGS[@]}" -DskipITs)

echo "== client-fx: unit and TestFX tests (headless)"
(cd "$ROOT/client-fx" && ./mvnw "${MVN_ARGS[@]}")

echo "CHECK OK"
