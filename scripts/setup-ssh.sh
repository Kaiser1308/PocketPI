#!/usr/bin/env bash
# Tạo $TOOLCHAIN/ssh.jar: JSch và phần Bouncy Castle nó dùng tới. Chạy một lần.
# Bỏ META-INF/versions để test trên máy tính dùng đúng những lớp Android sẽ dùng.
set -euo pipefail
. "$(dirname "$0")/env.sh"
[[ -f $SSH_JAR ]] && { echo "Đã có $SSH_JAR"; exit; }
m=https://maven-central.storage-download.googleapis.com/maven2
tmp=$(mktemp -d); trap 'rm -rf -- "$tmp"' EXIT
curl -fsSL $m/com/github/mwiede/jsch/2.28.10/jsch-2.28.10.jar -o "$tmp/jsch.jar" & a=$!
curl -fsSL $m/org/bouncycastle/bcprov-jdk18on/1.87/bcprov-jdk18on-1.87.jar -o "$tmp/bc.jar" & b=$!
wait $a; wait $b
sha256sum -c --quiet <<S
df69bf8c042e9335fdd11542eab6f27413105f4b9789c56f0ffaf5c72a2abc38  $tmp/jsch.jar
12d2d3dd82a9ec15e92ec7c7943ee64f6097c6dc12c07e984f1693b77565b9aa  $tmp/bc.jar
S
zip -qd "$tmp/jsch.jar" 'META-INF/versions/*' 'module-info.class' >/dev/null || true
zip -qd "$tmp/bc.jar" 'META-INF/*' 'module-info.class' >/dev/null || true
# JSch nạp thuật toán theo tên lớp nên giữ nguyên cả thư viện, chỉ bỏ phần Bouncy Castle không ai gọi.
cat >"$tmp/rules" <<'R'
-keep class com.jcraft.jsch.** { *; }
-dontobfuscate
-dontoptimize
-dontwarn **
-keepattributes *
R
java -cp "$TOOLS/lib/d8.jar" com.android.tools.r8.R8 --classfile --release --lib "$ANDROID_JAR" --pg-conf "$tmp/rules" \
 --output "$tmp/ssh.jar" "$tmp/jsch.jar" "$tmp/bc.jar" 2>"$tmp/log" || { cat "$tmp/log"; exit 1; }
mv "$tmp/ssh.jar" "$SSH_JAR"; echo "Xong: $SSH_JAR"
