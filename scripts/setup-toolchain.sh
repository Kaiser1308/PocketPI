#!/usr/bin/env bash
# Tải Kotlin 2.1.21, Android build-tools 36 và android.jar 35, có kiểm tra mã băm. Chạy một lần.
set -euo pipefail
. "$(dirname "$0")/env.sh"
[[ -x $KOTLIN/bin/kotlinc && -x $TOOLS/aapt2 && -f $ANDROID_JAR ]] && { echo "Đã có bộ build"; exit; }
tmp=$(mktemp -d); trap 'rm -rf -- "$tmp"' EXIT
mkdir -p "$TOOLCHAIN/x"
get(){ # url, lệnh kiểm tra, mã băm, tên thư mục
 curl -fsSL "$1" -o "$tmp/$4.zip"
 echo "$3  $tmp/$4.zip" | "$2" -c --quiet
 mkdir -p "$TOOLCHAIN/x/$4"; unzip -qo "$tmp/$4.zip" -d "$TOOLCHAIN/x/$4"
}
g=https://dl.google.com/android/repository
get https://github.com/JetBrains/kotlin/releases/download/v2.1.21/kotlin-compiler-2.1.21.zip sha256sum 1ba08a8b45da99339a0601134cc037b54cf85e9bc0edbe76dcbd27c2d684a977 kotlin-compiler-2.1.21 & a=$!
get $g/build-tools_r36_linux.zip sha1sum b0b6376977657e8ad9b969bacf4093601da2c6fb build-tools_r36_linux & b=$!
get $g/platform-35_r02.zip sha1sum 0bb560a90a7a2cbd0dd8348224d518b638fe7949 platform-35_r02 & c=$!
wait $a; wait $b; wait $c
cd "$TOOLCHAIN"
ln -sfn x/kotlin-compiler-2.1.21/kotlinc kotlinc
ln -sfn "$(dirname "$(find x/build-tools_r36_linux -maxdepth 3 -name aapt2)")" build-tools
ln -sfn "$(dirname "$(find x/platform-35_r02 -maxdepth 3 -name android.jar)")" platform
echo "Xong: $TOOLCHAIN"
