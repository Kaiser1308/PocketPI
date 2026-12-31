#!/usr/bin/env bash
# Build APK có ký: KS=khóa.p12 KSPASS=tệp-mật-khẩu scripts/build.sh
# Bản thử cài song song, tên gói riêng: thêm --preview
# Chỉ biên dịch, không ký:            scripts/build.sh --check
set -euo pipefail
. "$(dirname "$0")/env.sh"
out=$PWD/out; mkdir -p "$out"
manifest=app/AndroidManifest.xml res=app/res suffix=
if [[ ${1:-} == --preview ]]; then
 suffix=-preview
 sed -e 's/package="vn.pocketpi.lab"/package="vn.pocketpi.lab.preview"/' -e 's/android:label="PocketPi"/android:label="PocketPi Preview"/' \
  -e 's/android:name="\./android:name="vn.pocketpi.lab./g' "$manifest" >"$out/preview-manifest.xml"
 manifest=$out/preview-manifest.xml
 # Lối tắt ghi thẳng tên gói. Tên lớp (targetClass) không đổi giữa hai bản.
 res=$out/preview-res; rm -rf "$res"; cp -r app/res "$res"
 sed -i 's/android:targetPackage="vn.pocketpi.lab"/android:targetPackage="vn.pocketpi.lab.preview"/' "$res/xml/shortcuts.xml"
fi
"$TOOLS/aapt2" compile --dir "$res" -o "$out/res.zip"
"$TOOLS/aapt2" link -o "$out/base.apk" -I "$ANDROID_JAR" --manifest "$manifest" "$out/res.zip"
"$KOTLIN/bin/kotlinc" -jvm-target 1.8 -cp "$ANDROID_JAR:$SSH_JAR" app/src/*.kt -d "$out/code.jar"
rm -rf "$out"/classes*.dex "$out/r8"; mkdir -p "$out/r8"
java -cp "$TOOLS/lib/d8.jar" com.android.tools.r8.R8 --release --lib "$ANDROID_JAR" --min-api 28 --pg-conf scripts/r8.pro \
 --output "$out/r8" "$out/code.jar" "$SSH_JAR" "$KOTLIN/lib/kotlin-stdlib.jar" >"$out/r8.log" 2>&1 || { cat "$out/r8.log"; exit 1; }
mv "$out"/r8/classes*.dex "$out"  # R8 còn chép kèm tài nguyên của thư viện, app không cần
[[ ${1:-} == --check ]] && { sha256sum "$out"/classes*.dex; exit; }
: "${KS:?Cần KS=đường dẫn khóa ký .p12}" "${KSPASS:?Cần KSPASS=tệp chứa mật khẩu}"
KS=$(realpath "$KS"); KSPASS=$(realpath "$KSPASS")
(cd "$out" && zip -q base.apk classes*.dex)
(cd app && zip -0q "$out/base.apk" lib/arm64-v8a/*.so assets/base.gz assets/voice/* && zip -qr "$out/base.apk" assets/ui)
version=$(sed -n 's/.*versionName="\([^"]*\)".*/\1/p' app/AndroidManifest.xml)
"$TOOLS/zipalign" -f -P 16 4 "$out/base.apk" "$out/aligned.apk"
"$TOOLS/apksigner" sign --ks "$KS" --ks-pass "file:$KSPASS" --out "$out/PocketPi-$version$suffix.apk" "$out/aligned.apk"
"$TOOLS/apksigner" verify --print-certs "$out/PocketPi-$version$suffix.apk"
echo "$out/PocketPi-$version$suffix.apk"
