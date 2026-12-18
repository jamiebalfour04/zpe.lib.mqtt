#!/usr/bin/env bash
set -euo pipefail
GRAAL_HOME="${GRAAL_HOME:-${GRAALVM_HOME:-$HOME/.sdkman/candidates/java/current}}"
if [[ "${RUNNER_OS:-}" == "Windows" && "$GRAAL_HOME" == *:* ]]; then GRAAL_HOME="$(cygpath -u "$GRAAL_HOME")"; fi
RUNTIME_JAR="${ZPE_RUNTIME_JAR:-}"
BUILDER_CP="${ZPE_BUILDER_CP:-$RUNTIME_JAR}"
DEPENDENCY_DIR="${ZPE_DEPENDENCY_DIR:-build/native-dependencies}"
BUILD_DIR="${BUILD_DIR:-build/native-generic}"
if [[ -z "$RUNTIME_JAR" || ! -f "$RUNTIME_JAR" ]]; then printf 'Set ZPE_RUNTIME_JAR to the ZPE runtime JAR containing the generic plugin SDK.\n' >&2; exit 1; fi
JAVAC_BIN="$GRAAL_HOME/bin/javac"; [[ "${RUNNER_OS:-}" == "Windows" ]] && JAVAC_BIN="$GRAAL_HOME/bin/javac.exe"
if [[ ! -f "$JAVAC_BIN" ]]; then JAVAC_BIN="$(command -v javac.exe 2>/dev/null || command -v javac 2>/dev/null || true)"; fi
if [[ -z "$JAVAC_BIN" || ! -f "$JAVAC_BIN" ]]; then printf 'Java compiler was not found.\n' >&2; exit 1; fi
JAR_BIN="$GRAAL_HOME/bin/jar"; [[ "${RUNNER_OS:-}" == "Windows" ]] && JAR_BIN="$GRAAL_HOME/bin/jar.exe"
if [[ ! -f "$JAR_BIN" ]]; then JAR_BIN="$(command -v jar.exe 2>/dev/null || command -v jar 2>/dev/null || true)"; fi
if [[ -z "$JAR_BIN" || ! -f "$JAR_BIN" ]]; then printf 'Java archive tool was not found.\n' >&2; exit 1; fi
mkdir -p "$BUILD_DIR/classes/META-INF" "$BUILD_DIR/fat"
SEP=":"; [[ "${RUNNER_OS:-}" == "Windows" ]] && SEP=";"
CP="$RUNTIME_JAR"; for dependency in "$DEPENDENCY_DIR"/*.jar; do CP="$CP$SEP$dependency"; done
"$JAVAC_BIN" --release 11 -cp "$CP" -d "$BUILD_DIR/classes" src/MqttSdkPlugin.java
cp META-INF/zpe-native-plugin.properties "$BUILD_DIR/classes/META-INF/"
for dependency in "$DEPENDENCY_DIR"/*.jar; do
  dependency_path="$(cd "$(dirname "$dependency")" && pwd)/$(basename "$dependency")"
  (cd "$BUILD_DIR/fat" && "$JAR_BIN" xf "$dependency_path")
done
cp -R "$BUILD_DIR/classes/." "$BUILD_DIR/fat/"
jar cf "$BUILD_DIR/zpe.lib.mqtt.jar" -C "$BUILD_DIR/fat" .
java -cp "$BUILDER_CP" jamiebalfour.zpe.core.plugins.ZPEPluginNativeBuilder "$BUILD_DIR/zpe.lib.mqtt.jar" "$GRAAL_HOME"
