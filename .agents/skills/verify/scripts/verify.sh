#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../../.." && pwd)"
cd "$REPO_ROOT"

LOG_DIR="${TMPDIR:-/tmp}/couple-noti-verify"
mkdir -p "$LOG_DIR"

cmd="${1:-help}"
shift || true

ensure_jdk17_if_available() {
  if [[ -n "${JAVA_HOME:-}" && -x "${JAVA_HOME}/bin/java" ]]; then
    if "${JAVA_HOME}/bin/java" -version 2>&1 | head -n 1 | grep -q '"17\.'; then
      return
    fi
  fi
  for candidate in \
    /usr/lib/jvm/java-17-openjdk-amd64 \
    /usr/lib/jvm/java-17-openjdk-arm64 \
    /usr/lib/jvm/temurin-17-jdk-amd64; do
    if [[ -x "$candidate/bin/java" ]]; then
      export JAVA_HOME="$candidate"
      export PATH="$JAVA_HOME/bin:$PATH"
      return
    fi
  done
}

print_junit_summary() {
  local xml_dir="$REPO_ROOT/app/build/test-results/testDebugUnitTest"
  if [[ ! -d "$xml_dir" ]]; then
    echo "WARN: No JUnit XML directory found at $xml_dir"
    return
  fi
  python3 - "$xml_dir" <<'PY'
import glob, os, sys, xml.etree.ElementTree as ET

xml_dir = sys.argv[1]
files = sorted(glob.glob(os.path.join(xml_dir, "TEST-*.xml")))
if not files:
    print("WARN: No TEST-*.xml files found.")
    sys.exit(0)

total_t = total_f = total_e = total_s = 0
print("JUnit Evidence:")
for path in files:
    root = ET.parse(path).getroot()
    name = root.attrib.get("name", os.path.basename(path)).split(".")[-1]
    t = int(root.attrib.get("tests", 0))
    f = int(root.attrib.get("failures", 0))
    e = int(root.attrib.get("errors", 0))
    s = int(root.attrib.get("skipped", 0))
    time_s = root.attrib.get("time", "0")
    total_t += t; total_f += f; total_e += e; total_s += s
    status = "PASS" if (f == 0 and e == 0) else "FAIL"
    print(f"  [{status}] {name}: tests={t} failures={f} errors={e} skipped={s} ({time_s}s)")
print(f"Total: tests={total_t} failures={total_f} errors={total_e} skipped={total_s}")
PY
}

case "$cmd" in
  doctor)
    ensure_jdk17_if_available
    chmod +x ./gradlew 2>/dev/null || true
    echo "=== couple-noti doctor ==="
    echo "repo:         $REPO_ROOT"
    echo "gradlew:      $(test -x ./gradlew && echo 'executable' || echo 'NOT executable')"
    echo "java:         $(java -version 2>&1 | head -n 1)"
    echo "JAVA_HOME:    ${JAVA_HOME:-<unset>}"
    echo "ANDROID_HOME: ${ANDROID_HOME:-<unset>}"
    if [[ -f local.properties ]]; then
      echo "local.props:  present"
    elif [[ -n "${ANDROID_HOME:-}" && -d "${ANDROID_HOME}" ]]; then
      echo "sdk:          found at $ANDROID_HOME"
    else
      echo "WARN: Neither local.properties nor ANDROID_HOME directory detected."
    fi
    ;;

  test)
    ensure_jdk17_if_available
    chmod +x ./gradlew 2>/dev/null || true
    filter="${1:-}"
    log_file="$LOG_DIR/test.log"
    extra_args=()
    if [[ -n "$filter" ]]; then
      extra_args+=(--tests "*${filter}*")
    fi
    if ./gradlew testDebugUnitTest "${extra_args[@]}" --console=plain -q >"$log_file" 2>&1; then
      echo "GRADLE: testDebugUnitTest SUCCEEDED${filter:+ (filter=$filter)}"
      print_junit_summary
    else
      echo "GRADLE: testDebugUnitTest FAILED (showing last 50 lines of $log_file):"
      tail -n 50 "$log_file"
      print_junit_summary || true
      exit 1
    fi
    ;;

  build)
    ensure_jdk17_if_available
    chmod +x ./gradlew 2>/dev/null || true
    log_file="$LOG_DIR/build.log"
    if ./gradlew assembleDebug --console=plain -q >"$log_file" 2>&1; then
      apk="$REPO_ROOT/app/build/outputs/apk/debug/app-debug.apk"
      echo "GRADLE: assembleDebug SUCCEEDED"
      if [[ -f "$apk" ]]; then
        ls -lh "$apk"
      else
        echo "ERROR: Expected APK missing at $apk"
        exit 1
      fi
    else
      echo "GRADLE: assembleDebug FAILED (showing last 60 lines of $log_file):"
      tail -n 60 "$log_file"
      exit 1
    fi
    ;;

  format)
    ensure_jdk17_if_available
    chmod +x ./gradlew 2>/dev/null || true
    log_file="$LOG_DIR/format.log"
    if ./gradlew spotlessApply --console=plain -q >"$log_file" 2>&1; then
      echo "GRADLE: spotlessApply SUCCEEDED"
    else
      echo "GRADLE: spotlessApply FAILED (showing last 50 lines of $log_file):"
      tail -n 50 "$log_file"
      exit 1
    fi
    ;;

  format-check)
    ensure_jdk17_if_available
    chmod +x ./gradlew 2>/dev/null || true
    log_file="$LOG_DIR/format-check.log"
    if ./gradlew spotlessCheck --console=plain -q >"$log_file" 2>&1; then
      echo "GRADLE: spotlessCheck SUCCEEDED"
    else
      echo "GRADLE: spotlessCheck FAILED (showing last 50 lines of $log_file):"
      tail -n 50 "$log_file"
      exit 1
    fi
    ;;

  clean-logs)
    rm -rf "$LOG_DIR"
    echo "Cleaned temporary logs at $LOG_DIR (proof XML/APK artifacts preserved)."
    ;;

  *)
    echo "Usage: bash .agents/skills/verify/scripts/verify.sh {doctor|format|format-check|test [ClassFilter]|build|clean-logs}"
    exit 1
    ;;
esac
