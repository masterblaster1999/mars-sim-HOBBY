#!/usr/bin/env sh

set -eu

MVNW_DIR="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
WRAPPER_DIR="$MVNW_DIR/.mvn/wrapper"
WRAPPER_PROPS="$WRAPPER_DIR/maven-wrapper.properties"

if [ ! -f "$WRAPPER_PROPS" ]; then
  echo "[ERROR] Missing Maven wrapper properties file: $WRAPPER_PROPS" >&2
  exit 1
fi

DIST_URL="$(sed -n 's/^distributionUrl=//p' "$WRAPPER_PROPS" | head -n 1)"
if [ -z "$DIST_URL" ]; then
  echo "[ERROR] distributionUrl was not found in $WRAPPER_PROPS" >&2
  exit 1
fi

DIST_FILE="$(basename "$DIST_URL")"
DIST_ARCHIVE="$WRAPPER_DIR/$DIST_FILE"
DIST_DIR="${DIST_FILE%-bin.zip}"
MAVEN_HOME="$WRAPPER_DIR/$DIST_DIR"

mkdir -p "$WRAPPER_DIR"

download_archive() {
  if command -v curl >/dev/null 2>&1; then
    curl -fsSL "$DIST_URL" -o "$DIST_ARCHIVE"
    return 0
  fi

  if command -v wget >/dev/null 2>&1; then
    wget -q "$DIST_URL" -O "$DIST_ARCHIVE"
    return 0
  fi

  echo "[ERROR] Could not download Maven distribution. Install curl or wget." >&2
  return 1
}

if [ ! -f "$DIST_ARCHIVE" ]; then
  echo "[INFO] Downloading Maven distribution from:"
  echo "       $DIST_URL"
  download_archive
fi

if [ ! -x "$MAVEN_HOME/bin/mvn" ]; then
  echo "[INFO] Extracting Maven distribution..."
  if command -v unzip >/dev/null 2>&1; then
    unzip -qo "$DIST_ARCHIVE" -d "$WRAPPER_DIR"
  else
    echo "[ERROR] unzip is required to extract $DIST_ARCHIVE" >&2
    exit 1
  fi
fi

exec "$MAVEN_HOME/bin/mvn" "$@"
