#!/usr/bin/env bash
# Chạy mọi bộ test song song. Log ở out/log. Cần uv, node >= 22.19, java và Chromium của Playwright.
# Đặt CHROME=/đường/dẫn/chrome nếu máy không có Chromium trong ~/.cache/ms-playwright.
set -uo pipefail
. "$(dirname "$0")/env.sh"
[[ -d .runtime && -f app/assets/base.gz ]] || { echo "Chạy scripts/fetch-runtime.sh trước"; exit 1; }
export CHROME=${CHROME:-$(ls -d ~/.cache/ms-playwright/chromium-*/chrome-linux*/chrome 2>/dev/null | sort -V | tail -1)}
rm -rf out/log; mkdir -p out/log
run(){ local n=$1 s=$SECONDS; shift
 if timeout 170 "$@" >"out/log/$n.log" 2>&1; then echo "ĐẠT  $n $((SECONDS-s))s"; else echo "HỎNG $n (xem out/log/$n.log)"; return 1; fi; }
runtime(){ "$KOTLIN/bin/kotlinc" app/src/Runtime.kt tests/TestRuntime.kt -include-runtime -d out/test.jar && java -jar out/test.jar; }
# Không đưa android.jar vào: luật và bộ chấm của mục tiêu phải là Kotlin thuần.
goal(){ "$KOTLIN/bin/kotlinc" app/src/GoalRules.kt app/src/GoalCheck.kt app/src/ReadOnly.kt tests/TestGoalRules.kt tests/TestGoalCheck.kt tests/TestReadOnly.kt -include-runtime -d out/goal.jar && java -cp out/goal.jar TestGoalRulesKt && java -cp out/goal.jar TestGoalCheckKt && java -cp out/goal.jar TestReadOnlyKt; }
export -f runtime goal
pids=()
run ui uv run -q --no-project --with playwright python tests/test_ui.py & pids+=($!)
run voice uv run -q --no-project --with playwright python tests/test_voice.py & pids+=($!)
run talk uv run -q --no-project --with playwright python tests/test_talk.py & pids+=($!)
for t in rpc warm deny install key ssh_tool; do run $t python3 tests/test_$t.py & pids+=($!); done
run ssh tests/test_ssh.sh & pids+=($!)
run main scripts/test-main.sh & pids+=($!)
run runtime bash -c runtime & pids+=($!)
run goal bash -c goal & pids+=($!)
bad=0; for p in "${pids[@]}"; do wait "$p" || bad=1; done
exit $bad
