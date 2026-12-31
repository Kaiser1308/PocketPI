#!/usr/bin/env bash
# Ssh.kt và ssh.jar với server SSH thật.
set -euo pipefail
. "$(dirname "$0")/../scripts/env.sh"
d=$(mktemp -d); trap 'rm -rf -- "$d"' EXIT
"$KOTLIN/bin/kotlinc" -nowarn -jvm-target 1.8 -cp "$SSH_JAR" app/src/Ssh.kt tests/TestSsh.kt -d "$d/t.jar"
coproc S { exec uv run -q --no-project --with asyncssh --with bcrypt python tests/ssh_server.py "$d"; }
read -r ports <&"${S[0]}"
java -cp "$d/t.jar:$SSH_JAR:$KOTLIN/lib/kotlin-stdlib.jar" TestSshKt "$d" $ports
