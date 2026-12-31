#!/usr/bin/env bash
# Build APK có ký: KS=khóa.p12 KSPASS=tệp-mật-khẩu scripts/build.sh
# Chỉ biên dịch, không ký:           scripts/build.sh --check
set -euo pipefail
. "$(dirname "$0")/env.sh"
out=$PWD/out; mkdir -p "$out"
"$TOOLS/aapt2" compile --dir app/res -o "$out/res.zip"
"$TOOLS/aapt2" link -o "$out/base.apk" -I "$ANDROID_JAR" --manifest app/AndroidManifest.xml "$out/res.zip"
"$KOTLIN/bin/kotlinc" -jvm-target 1.8 -cp "$ANDROID_JAR" app/src/*.kt -d "$out/code.jar"
"$TOOLS/d8" --lib "$ANDROID_JAR" --min-api 28 --output "$out" "$out/code.jar" "$KOTLIN/lib/kotlin-stdlib.jar" >"$out/d8.log" 2>&1
[[ ${1:-} == --check ]] && { sha256sum "$out/classes.dex"; exit; }
: "${KS:?Cần KS=đường dẫn khóa ký .p12}" "${KSPASS:?Cần KSPASS=tệp chứa mật khẩu}"
KS=$(realpath "$KS"); KSPASS=$(realpath "$KSPASS")
(cd "$out" && zip -q base.apk classes.dex)
(cd app && zip -0q "$out/base.apk" lib/arm64-v8a/*.so assets/base.gz assets/voice/* && zip -qr "$out/base.apk" assets/ui)
version=$(sed -n 's/.*versionName="\([^"]*\)".*/\1/p' app/AndroidManifest.xml)
"$TOOLS/zipalign" -f -P 16 4 "$out/base.apk" "$out/aligned.apk"
"$TOOLS/apksigner" sign --ks "$KS" --ks-pass "file:$KSPASS" --out "$out/PocketPi-$version.apk" "$out/aligned.apk"
"$TOOLS/apksigner" verify --print-certs "$out/PocketPi-$version.apk"
echo "$out/PocketPi-$version.apk"
