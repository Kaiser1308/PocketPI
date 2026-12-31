#!/usr/bin/env bash
set -eu
b=${TOOLS:-$PWD/../bt/android-16}
a=${ANDROID_JAR:-$PWD/../android-35/android.jar}
k=${KOTLIN:-$PWD/../kotlinc}
mkdir -p out
"$b/aapt2" compile --dir res -o out/res.zip
"$b/aapt2" link -o out/base.apk -I "$a" --manifest AndroidManifest.xml out/res.zip
"$k/bin/kotlinc" -jvm-target 1.8 -cp "$a" Main.kt Voice.kt Runtime.kt -d out/code.jar
"$b/d8" --lib "$a" --min-api 28 --output out out/code.jar "$k/lib/kotlin-stdlib.jar" >out/d8.log 2>&1
(cd out; zip -q base.apk classes.dex)
zip -0q out/base.apk lib/arm64-v8a/*.so assets/base.gz assets/voice/*
zip -qr out/base.apk assets/ui
"$b/zipalign" -f -P 16 4 out/base.apk out/aligned.apk
"$b/apksigner" sign --ks "${KS:-../dev.p12}" --ks-pass "file:${KSPASS:-../pass}" --out PocketPi-0.7.apk out/aligned.apk
"$b/apksigner" verify --verbose --print-certs PocketPi-0.7.apk
