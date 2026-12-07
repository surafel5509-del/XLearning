#!/usr/bin/env bash
# Compiles core/common + domain + pure-JVM unit tests with standalone kotlinc (no Android SDK needed)
# and executes them via tools/jvm_harness. Android/Room/Compose/Robolectric tests still require Gradle + Android SDK.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

KOTLINC_BIN="${KOTLINC_HOME:-tools/content_pipeline/cache/tools/kotlinc/bin}"
LIB_DIR="${KOTLIN_LIB_DIR:-tools/content_pipeline/cache/tools/kotlinc/lib}"

if [ -z "${JAVA_HOME:-}" ] || [ ! -x "$JAVA_HOME/bin/java" ]; then
  JR="$(find tools/.venv -type d -path '*/jdk4py/java-runtime' 2>/dev/null | head -n 1 || true)"
  if [ -n "$JR" ]; then export JAVA_HOME="$JR"; fi
fi
if [ -n "${JAVA_HOME:-}" ]; then export PATH="$JAVA_HOME/bin:$PATH"; fi

OUT="tools/content_pipeline/cache/jvm_build"
mkdir -p "$OUT"

"$KOTLINC_BIN/kotlinc" \
  app/src/main/java/com/englishmaster/academy/core/common \
  app/src/main/java/com/englishmaster/academy/domain \
  app/src/test/java/com/englishmaster/academy/domain \
  tools/jvm_harness/MiniJUnit.kt tools/jvm_harness/MiniTruth.kt \
  tools/jvm_harness/JvmTestRunner.kt \
  -cp "$LIB_DIR/kotlinx-coroutines-core-jvm.jar" \
  -include-runtime -d "$OUT/jvm_tests.jar"

CP="$OUT/jvm_tests.jar:$LIB_DIR/kotlinx-coroutines-core-jvm.jar"
if [ -n "${JAVA_HOME:-}" ]; then "$JAVA_HOME/bin/java" -cp "$CP" tools.jvmharness.JvmTestRunner; else java -cp "$CP" tools.jvmharness.JvmTestRunner; fi
