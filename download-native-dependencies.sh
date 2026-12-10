#!/usr/bin/env bash
set -euo pipefail
DESTINATION="${1:-build/native-dependencies}"
mkdir -p "$DESTINATION"
curl -fsSL --retry 8 --retry-all-errors --retry-delay 5 \
  "https://repo.maven.apache.org/maven2/org/fusesource/mqtt-client/mqtt-client/1.7/mqtt-client-1.7.jar" \
  -o "$DESTINATION/mqtt-client-1.7.jar"
curl -fsSL --retry 8 --retry-all-errors --retry-delay 5 \
  "https://repo.maven.apache.org/maven2/org/fusesource/hawtbuf/hawtbuf/1.9/hawtbuf-1.9.jar" \
  -o "$DESTINATION/hawtbuf-1.9.jar"
curl -fsSL --retry 8 --retry-all-errors --retry-delay 5 \
  "https://repo.maven.apache.org/maven2/org/fusesource/hawtdispatch/hawtdispatch/1.19/hawtdispatch-1.19.jar" \
  -o "$DESTINATION/hawtdispatch-1.19.jar"
curl -fsSL --retry 8 --retry-all-errors --retry-delay 5 \
  "https://repo.maven.apache.org/maven2/org/fusesource/hawtdispatch/hawtdispatch-transport/1.19/hawtdispatch-transport-1.19.jar" \
  -o "$DESTINATION/hawtdispatch-transport-1.19.jar"
