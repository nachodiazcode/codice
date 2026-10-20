#!/bin/sh
# Compila Códice y deja target/codice.jar listo para macOS, Windows y Linux.
set -e
ROOT=$(CDPATH= cd -- "$(dirname "$0")" && pwd)
cd "$ROOT"

if [ -z "$JAVA_HOME" ]; then
  if [ -x /opt/homebrew/opt/openjdk@17/bin/java ]; then
    JAVA_HOME=/opt/homebrew/opt/openjdk@17
  elif [ -x /usr/libexec/java_home ]; then
    JAVA_HOME=$(/usr/libexec/java_home 2>/dev/null || true)
  fi
fi
if [ -n "$JAVA_HOME" ]; then
  export JAVA_HOME
  export PATH="$JAVA_HOME/bin:$PATH"
fi

if [ -x "$ROOT/mvnw" ]; then
  MVN="$ROOT/mvnw"
elif command -v mvn >/dev/null 2>&1; then
  MVN=$(command -v mvn)
elif [ -x /tmp/maven-dist/apache-maven-3.9.11/bin/mvn ]; then
  MVN=/tmp/maven-dist/apache-maven-3.9.11/bin/mvn
elif [ -x /opt/homebrew/bin/mvn ]; then
  MVN=/opt/homebrew/bin/mvn
else
  echo "No encuentro Maven. Instálalo (brew install maven) o deja el wrapper mvnw en esta carpeta." >&2
  exit 1
fi

exec "$MVN" -q package
