#!/usr/bin/env bash
# Standalone DSP functional tests: synthetic PCM, no Android device, SDK, signing key, or network.
set -euo pipefail
repo="$(cd "$(dirname "$0")/../.." && pwd)"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
source="$repo/app/src/main/java/com/jimpraise/instru/StudioVocalFx.kt"
spec="$repo/tools/tests/StudioVocalFxSpec.kt"
if command -v kotlinc >/dev/null; then
    kotlinc "$source" "$spec" -include-runtime -d "$tmp/spec.jar"
    java -jar "$tmp/spec.jar" "$tmp"
elif [ -n "${GRADLE_HOME:-}" ]; then
    lib="$GRADLE_HOME/lib"
    stdlib="$(find "$lib" -maxdepth 1 -name 'kotlin-stdlib-*.jar' -print -quit)"
    [ -n "$stdlib" ] || { echo "No kotlin-stdlib under $lib"; exit 1; }
    java -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
        -no-stdlib -no-reflect -classpath "$stdlib" -d "$tmp/spec.jar" "$source" "$spec"
    java -cp "$tmp/spec.jar:$stdlib" com.jimpraise.instru.StudioVocalFxSpecKt "$tmp"
else
    echo 'Use Kotlin 1.9+ (kotlinc), or set GRADLE_HOME to a Gradle 8.10.2 distribution.'
    exit 1
fi
