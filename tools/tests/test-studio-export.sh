#!/usr/bin/env bash
# Standalone PCM mixer/encoder test. No Android device, SDK, signing key or network.
# Also exercises the production vocal FX cache with a synthetic gate fixture.
set -euo pipefail
repo="$(cd "$(dirname "$0")/../.." && pwd)"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
source="$repo/app/src/main/java/com/jimpraise/instru"
spec="$repo/tools/tests/StudioExportSpec.kt"
jar="${JUMP3R_JAR:-}"
if [ -z "$jar" ]; then
    jar="$(find "${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1/de.sciss/jump3r/1.0.5" \
      -name 'jump3r-1.0.5.jar' -print -quit 2>/dev/null || true)"
fi
[ -f "$jar" ] || { echo 'Set JUMP3R_JAR to the Maven Central jump3r-1.0.5.jar.'; exit 1; }

# Reuse the production model declarations without its Android Context/Compose store code.
{
    printf 'package com.jimpraise.instru\n'
    awk '/^const val STUDIO_SR/{copying=1} /^object StudioIds/{exit} copying' "$source/StudioModel.kt"
} > "$tmp/StudioModelTypes.kt"
sources=("$source/StudioExport.kt" "$source/StudioVocalFx.kt" "$source/StudioFxCache.kt" "$tmp/StudioModelTypes.kt" "$spec")
if command -v kotlinc >/dev/null; then
    kotlinc "${sources[@]}" -classpath "$jar" -include-runtime -d "$tmp/spec.jar"
    classpath="$tmp/spec.jar:$jar"
elif [ -n "${GRADLE_HOME:-}" ]; then
    lib="$GRADLE_HOME/lib"
    stdlib="$(find "$lib" -maxdepth 1 -name 'kotlin-stdlib-*.jar' -print -quit)"
    [ -n "$stdlib" ] || { echo "No kotlin-stdlib under $lib"; exit 1; }
    java -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
        -no-stdlib -no-reflect -classpath "$stdlib:$jar" -d "$tmp/spec.jar" "${sources[@]}"
    classpath="$tmp/spec.jar:$stdlib:$jar"
else
    echo 'Use Kotlin 1.9+ (kotlinc), or set GRADLE_HOME to a Gradle 8.10.2 distribution.'
    exit 1
fi
# Deliberately deny the desktop javax.sound APIs to check the mobile-compatible encoder.
java --limit-modules java.base -cp "$classpath" com.jimpraise.instru.StudioExportSpecKt "$tmp"
if command -v ffprobe >/dev/null; then
    result="$(ffprobe -v error -show_entries stream=codec_name,channels,sample_rate,bit_rate -of default=nw=1 "$tmp/tone.mp3")"
    printf '%s\n' "$result"
    grep -qx 'codec_name=mp3' <<< "$result"
    grep -qx 'channels=2' <<< "$result"
    grep -qx 'sample_rate=44100' <<< "$result"
    grep -qx 'bit_rate=192000' <<< "$result"
fi
