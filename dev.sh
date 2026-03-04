#!/usr/bin/env bash
set -euo pipefail

usage() {
  cat <<'EOF'
Usage:
  ./dev.sh [build|dist|run-swing|run-console|ui-smoke] [--with-tests] [-- app args...]

Examples:
  ./dev.sh build
  ./dev.sh run-swing -- -new -noaudio
  ./dev.sh run-console -- -new -timeratio 256
EOF
}

task="run-swing"
with_tests=0
app_args=()

if [[ "${1:-}" == "-h" || "${1:-}" == "--help" ]]; then
  usage
  exit 0
fi

if [[ $# -gt 0 && "${1:0:1}" != "-" ]]; then
  task="$1"
  shift
fi

while [[ $# -gt 0 ]]; do
  case "$1" in
    --with-tests)
      with_tests=1
      shift
      ;;
    --)
      shift
      app_args=("$@")
      break
      ;;
    *)
      echo "[ERROR] Unknown argument: $1" >&2
      usage
      exit 1
      ;;
  esac
done

case "$task" in
  build|dist|run-swing|run-console|ui-smoke) ;;
  *)
    echo "[ERROR] Unknown task: $task" >&2
    usage
    exit 1
    ;;
esac

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$repo_root"

if command -v mvn >/dev/null 2>&1; then
  maven_cmd=("mvn")
elif [[ -x "$repo_root/mvnw" ]]; then
  maven_cmd=("$repo_root/mvnw")
else
  echo "[ERROR] Maven was not found. Use ./mvnw (recommended) or install Maven." >&2
  exit 1
fi

build_args=()
if [[ $with_tests -eq 0 ]]; then
  build_args+=("-DskipTests")
fi

run_maven() {
  local args=("$@")
  echo "[INFO] mvn ${args[*]}"
  "${maven_cmd[@]}" "${args[@]}"
}

assert_source_pattern() {
  local path="$1"
  local pattern="$2"
  local description="$3"

  if [[ ! -f "$path" ]]; then
    echo "[ERROR] [SMOKE] Missing expected file: $path" >&2
    exit 1
  fi

  if ! grep -Eq "$pattern" "$path"; then
    echo "[ERROR] [SMOKE] Missing expected source pattern: $description ($path :: $pattern)" >&2
    exit 1
  fi

  echo "[SMOKE] PASS - $description"
}

find_latest_jar() {
  local pattern="$1"
  local jar_path
  jar_path="$(ls -1t $pattern 2>/dev/null | head -n 1 || true)"
  if [[ -z "$jar_path" ]]; then
    echo "[ERROR] Could not find JAR matching pattern: $pattern" >&2
    exit 1
  fi
  echo "$jar_path"
}

case "$task" in
  build)
    run_maven "${build_args[@]}" package
    ;;
  dist)
    run_maven "${build_args[@]}" -pl mars-sim-dist -am package
    ;;
  run-swing)
    run_maven "${build_args[@]}" -pl mars-sim-ui -am package
    swing_jar="$(find_latest_jar "mars-sim-ui/target/mars-sim-swing-*.jar")"
    echo "[INFO] java -jar $swing_jar ${app_args[*]}"
    java -jar "$swing_jar" "${app_args[@]}"
    ;;
  run-console)
    run_maven "${build_args[@]}" -pl mars-sim-headless -am package
    console_jar="$(find_latest_jar "mars-sim-headless/target/mars-sim-console-*.jar")"
    echo "[INFO] java -jar $console_jar ${app_args[*]}"
    java -jar "$console_jar" "${app_args[@]}"
    ;;
  ui-smoke)
    echo "[SMOKE] Starting Swing UI smoke checks"
    run_maven -DskipTests -pl mars-sim-ui -am compile
    run_maven -pl mars-sim-ui -am -Dtest=ImageLoaderTest,KeyboardNavigationUtilTest,ToolWindowMetadataSmokeTest -Dsurefire.failIfNoSpecifiedTests=false test

    assert_source_pattern "mars-sim-ui/src/main/java/com/mars_sim/ui/swing/desktop/ContentWindow.java" "KeyboardNavigationUtil\\.enhance\\(content\\)" "ContentWindow applies keyboard enhancement"
    assert_source_pattern "mars-sim-ui/src/main/java/com/mars_sim/ui/swing/docking/DockingAdapter.java" "KeyboardNavigationUtil\\.enhance\\(contentPanel\\)" "DockingAdapter applies keyboard enhancement"
    assert_source_pattern "mars-sim-ui/src/main/java/com/mars_sim/ui/swing/MainDesktopPane.java" "return callOnEdtAndWait\\(\\(\\) -> openToolWindowOnEdt\\(toolName\\)\\);" "MainDesktopPane wraps tool opening on EDT"
    assert_source_pattern "mars-sim-ui/src/main/java/com/mars_sim/ui/swing/docking/DockingWindow.java" "return callOnEdtAndWait\\(\\(\\) -> openToolWindowOnEdt\\(name\\)\\);" "DockingWindow wraps tool opening on EDT"

    echo "[SMOKE] Completed Swing UI smoke checks"
    ;;
esac
