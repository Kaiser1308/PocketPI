#!/usr/bin/env bash
# Tải Robolectric để test Main.kt trên máy tính. Chạy một lần, khoảng 500 MB.
set -euo pipefail
. "$(dirname "$0")/env.sh"
r=$TOOLCHAIN/robolectric; [[ -f $r/ok ]] && { echo "Đã có Robolectric"; exit; }
# Bản sao công khai của Maven Central do Google vận hành. Script chạy lại được, không tải lại phần đã có.
m=https://maven-central.storage-download.googleapis.com/maven2
mkdir -p "$r/lib" "$r/sdk"
[[ -x $r/coursier ]] || curl -fsSL https://github.com/coursier/launchers/raw/master/coursier -o "$r/coursier"; chmod +x "$r/coursier"
export COURSIER_CACHE=$r/cache
"$r/coursier" fetch -q -A jar,bundle,aar --no-default -r $m -r google org.robolectric:robolectric:4.14.1 junit:junit:4.13.2 >"$r/list" 2>"$r/log" & a=$!
sdk(){ local n=android-all-instrumented; [[ -f $r/sdk/$n-$1.jar ]] && return
 curl -fsSL --retry 5 --retry-delay 20 "$m/org/robolectric/$n/$1/$n-$1.jar" -o "$r/sdk/$n-$1.part"
 mv "$r/sdk/$n-$1.part" "$r/sdk/$n-$1.jar"; }
sdk 9-robolectric-4913185-2-i7 & b=$!
sdk 15-robolectric-12650502-i7 & c=$!
wait $a; wait $b; wait $c
while read -r f; do
 if [[ $f == *.aar ]]; then unzip -qp "$f" classes.jar >"$r/lib/$(basename "$f" .aar).jar"; else cp "$f" "$r/lib/"; fi
done <"$r/list"
rm -rf "$r/cache" "$r/coursier"; touch "$r/ok"; echo "Xong: $r"
