#!/usr/bin/env bash
# Runs production StudioStore with test-only Android Context/Compose adapters and the JSON API.
set -euo pipefail
repo="$(cd "$(dirname "$0")/../.." && pwd)"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
source="$repo/app/src/main/java/com/jimpraise/instru"
spec="$repo/tools/tests/StudioPersistenceSpec.kt"
jar="${ORG_JSON_JAR:-}"
[ -f "$jar" ] || { echo 'Set ORG_JSON_JAR to the Maven Central org.json:json:20240303 jar.'; exit 1; }
cat > "$tmp/Context.kt" <<'STUB'
package android.content
open class Context(val filesDir: java.io.File) {
    val applicationContext get() = this
}
STUB
cat > "$tmp/State.kt" <<'STUB'
package androidx.compose.runtime
import kotlin.reflect.KProperty
class MutableState<T>(var value: T)
fun <T> mutableStateOf(value: T) = MutableState(value)
operator fun <T> MutableState<T>.getValue(thisRef: Any?, property: KProperty<*>) = value
operator fun <T> MutableState<T>.setValue(thisRef: Any?, property: KProperty<*>, value: T) {
    this.value = value
}
STUB
cat > "$tmp/Send.kt" <<'STUB'
package com.jimpraise.instru
object StudioSend { val running = false }
@Suppress("UNUSED_PARAMETER")
fun tr(mg: String, fr: String, en: String) = en
STUB
sources=("$source/StudioModel.kt" "$source/StudioVocalFx.kt" "$tmp/Context.kt" "$tmp/State.kt" "$tmp/Send.kt" "$spec")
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
java --limit-modules java.base -cp "$classpath" com.jimpraise.instru.StudioPersistenceSpecKt "$tmp"
