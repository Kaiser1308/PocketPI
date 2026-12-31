#!/usr/bin/env bash
# Đo code Kotlin trên máy tính. So bản cũ: tests/bench/app.sh <thư-mục-chứa-app/src-cũ>
set -euo pipefail
. "$(dirname "$0")/../../scripts/env.sh"
src=${1:-app/src}; r=$TOOLCHAIN/robolectric; o=$(mktemp -d); trap 'rm -rf -- "$o"' EXIT
cp=$(printf '%s:' "$r"/lib/*.jar)
"$TOOLS/aapt2" compile --dir app/res -o "$o/res.zip"
"$TOOLS/aapt2" link -o "$o/res.apk" -I "$ANDROID_JAR" --manifest app/AndroidManifest.xml "$o/res.zip"
mkdir -p "$o/cfg/com/android/tools"
cat >"$o/cfg/com/android/tools/test_config.properties" <<P
android_merged_manifest=$PWD/app/AndroidManifest.xml
android_merged_assets=$PWD/app/assets
android_resource_apk=$o/res.apk
android_custom_package=vn.pocketpi.lab
P
"$KOTLIN/bin/kotlinc" -nowarn -jvm-target 1.8 -cp "$ANDROID_JAR:$SSH_JAR:$cp" "$src"/*.kt tests/bench/Bench.kt -d "$o/b.jar"
java -Drobolectric.offline=true -Drobolectric.dependency.dir="$r/sdk" -Djava.io.tmpdir="$o" \
 -cp "$o/cfg:$o/b.jar:$cp$KOTLIN/lib/kotlin-stdlib.jar:$ANDROID_JAR:$SSH_JAR" org.junit.runner.JUnitCore vn.pocketpi.lab.Bench 2>&1 | grep -E "BENCH|OK|Fail|Exception|Error|at vn" | sed 's/^BENCH //'
