#!/bin/sh
set -eu
APP_HOME=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
GRADLE_VERSION=8.9
GRADLE_HOME_DIR="${GRADLE_USER_HOME:-$HOME/.gradle}/auramusic-gradle/gradle-$GRADLE_VERSION"
if [ -x "$GRADLE_HOME_DIR/bin/gradle" ]; then
  exec "$GRADLE_HOME_DIR/bin/gradle" -p "$APP_HOME" "$@"
fi
mkdir -p "$(dirname "$GRADLE_HOME_DIR")"
ZIP="$(dirname "$GRADLE_HOME_DIR")/gradle-$GRADLE_VERSION-bin.zip"
if [ ! -f "$ZIP" ]; then
  if command -v curl >/dev/null 2>&1; then
    curl -fL "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" -o "$ZIP"
  elif command -v wget >/dev/null 2>&1; then
    wget "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" -O "$ZIP"
  else
    echo "Install Gradle $GRADLE_VERSION or curl/wget to bootstrap Gradle." >&2
    exit 1
  fi
fi
command -v unzip >/dev/null 2>&1 || { echo "unzip is required to install Gradle." >&2; exit 1; }
unzip -q -o "$ZIP" -d "$(dirname "$GRADLE_HOME_DIR")"
exec "$GRADLE_HOME_DIR/bin/gradle" -p "$APP_HOME" "$@"
