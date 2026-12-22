#!/usr/bin/env bash
# Builds the JuryFlow app image with jpackage on macOS/Linux (dry run of build-installer.ps1: same inputs, same jlink runtime,
# same launchers; the real Windows installer is an .msi made on Windows). Output: client-fx/target/installer/
#
#   client-fx/packaging/build-installer.sh [--skip-build]
#
# Needs JDK 21 (JAVA_HOME) with jlink and jpackage.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
root="$(cd "$here/../.." && pwd)"
version="1.2.1"
work="$root/client-fx/target/packaging"
out="$root/client-fx/target/installer"
: "${JAVA_HOME:?set JAVA_HOME to a JDK 21}"
export PATH="$JAVA_HOME/bin:$PATH"

if [ "${1:-}" != "--skip-build" ]; then
  (cd "$root/server" && ./mvnw -B -q package -DskipTests)
  (cd "$root/client-fx" && ./mvnw -B -q package -DskipTests)
fi
server_jar="$root/server/target/juryflow-server.jar"
[ -f "$server_jar" ] && [ -f "$root/client-fx/target/juryflow-client.jar" ] || { echo "Build output missing" >&2; exit 1; }

rm -rf "$work" "$out"
mkdir -p "$work/input" "$work/content/server" "$out"
cp "$root/client-fx/target/juryflow-client.jar" "$work/input/"
cp -R "$root/client-fx/target/lib" "$work/input/lib"
# Not in --input: jpackage would put the server jar on the client class path. The Windows script uses --app-content (files land
# in the installation root); on macOS that breaks the code signature, so the dry run copies them into Contents/app after jpackage.
cp "$server_jar" "$work/content/server/juryflow-server.jar"
cp "$here/juryflow.properties" "$work/content/juryflow.properties"

# No --strip-native-commands: the app starts the server with runtime/bin/java.
jlink --add-modules "$(cat "$here/modules.txt")" --strip-debug --no-header-files --no-man-pages --compress=zip-6 --output "$work/runtime"
"$work/runtime/bin/java" --list-modules | wc -l | xargs echo "runtime modules:"

jpackage --type app-image --name JuryFlow --app-version "$version" --vendor JuryFlow \
  --runtime-image "$work/runtime" --input "$work/input" --main-jar juryflow-client.jar \
  --main-class pt.ua.juryflow.client.Launcher --add-launcher "JuryFlowSmoke=$here/smoke-launcher.properties" \
  --dest "$out"
mkdir -p "$out/JuryFlow.app/Contents/app/server"
cp "$work/content/server/juryflow-server.jar" "$out/JuryFlow.app/Contents/app/server/"
cp "$work/content/juryflow.properties" "$out/JuryFlow.app/Contents/app/"
echo "App image: $out"
find "$out" -maxdepth 4 -name 'juryflow*' -o -maxdepth 4 -name 'JuryFlow*' | head -20
