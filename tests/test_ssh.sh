#!/usr/bin/env bash
# Ssh.kt và ssh.jar với server SSH thật, sau khi R8 cắt gọn bằng đúng luật của APK.
set -euo pipefail
. "$(dirname "$0")/../scripts/env.sh"
d=$(mktemp -d); trap 'rm -rf -- "$d"' EXIT
"$KOTLIN/bin/kotlinc" -nowarn -jvm-target 1.8 -cp "$SSH_JAR" app/src/Ssh.kt tests/TestSsh.kt -d "$d/t.jar"
{ cat scripts/r8.pro; echo '-keep class TestSshKt { *; }'; } >"$d/rules"
java -cp "$TOOLS/lib/d8.jar" com.android.tools.r8.R8 --classfile --release --lib "$ANDROID_JAR" --pg-conf "$d/rules" \
 --output "$d/r8.jar" "$d/t.jar" "$SSH_JAR" "$KOTLIN/lib/kotlin-stdlib.jar" >"$d/log" 2>&1 || { cat "$d/log"; exit 1; }
coproc S { exec uv run -q --no-project --with asyncssh --with bcrypt python tests/ssh_server.py "$d"; }
read -r ports <&"${S[0]}"
java -cp "$d/r8.jar" TestSshKt "$d" $ports
