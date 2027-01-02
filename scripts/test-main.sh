#!/usr/bin/env bash
# Test Main.kt bằng Robolectric. Thêm tên test để chỉ chạy test đó. GOLDEN=write để ghi lại mốc.
set -euo pipefail
. "$(dirname "$0")/env.sh"
r=$TOOLCHAIN/robolectric; o=$PWD/out/main-test
[[ -f $r/ok ]] || { echo "Chạy scripts/setup-robolectric.sh trước"; exit 1; }
rm -rf "$o"; mkdir -p "$o/cfg/com/android/tools" out/log
cp=$(printf '%s:' "$r"/lib/*.jar)
"$TOOLS/aapt2" compile --dir app/res -o "$o/res.zip"
"$TOOLS/aapt2" link -o "$o/res.apk" -I "$ANDROID_JAR" --manifest app/AndroidManifest.xml "$o/res.zip"
(cd app && zip -qr "$o/res.apk" assets/ui)
cat >"$o/cfg/com/android/tools/test_config.properties" <<P
android_merged_manifest=$PWD/app/AndroidManifest.xml
android_merged_assets=$PWD/app/assets
android_resource_apk=$o/res.apk
android_custom_package=vn.pocketpi.lab
P
"$KOTLIN/bin/kotlinc" -nowarn -jvm-target 1.8 -cp "$ANDROID_JAR:$SSH_JAR:$cp" app/src/*.kt tests/TestMain.kt tests/TestGoals.kt tests/TestGoalRun.kt tests/TestSurvey.kt -d "$o/test.jar"
# ssh.jar đứng cuối: Robolectric có sẵn Bouncy Castle riêng. Bộ test ssh mới kiểm đúng bản trong APK.
shard(){ java -Xmx1g -Drobolectric.offline=true -Drobolectric.dependency.dir="$r/sdk" -Djava.io.tmpdir="$o" \
 -cp "$o/cfg:$o/test.jar:$cp$KOTLIN/lib/kotlin-stdlib.jar:$ANDROID_JAR:$SSH_JAR" vn.pocketpi.lab.Shard "$@" 2>&1; }
# Mỗi nhóm là một máy ảo Java. Thêm nhóm thứ 8 làm máy 14 GB hết RAM và test quá giờ, nên ghép vào nhóm có sẵn.
# Mỗi test trong TestMain.kt, TestGoals.kt, TestGoalRun.kt và TestSurvey.kt phải có mặt đúng một lần ở đây.
groups=("chat customServerWithoutApproval goalRunStale goalRunStop goalRunReview" "network startup quickHome quickOpen talkAlone goalRunOutcomes surveyWords" "chatErrors folders quickSafe talkSafe googleEars cues surveyReplace surveyQuote" "warmProcess history notes surveyParse surveyExit" "settings checkAndUpdate quickBusy viewer goalRunOne goalRunUnsaved surveyCount" "servers goalReopen goalSessions goalRollback goalEdit goalProposal goalJudge goalAsk goalReject goalRace goalSecrets goalNoLinux surveyStrange" "workspace backup quickCold talkThenOpen surveyLimits")
[[ $(printf '%s\n' ${groups[@]} | sort) == $(sed -n 's/^ @Test fun \([A-Za-z]*\).*/\1/p' tests/TestMain.kt tests/TestGoals.kt tests/TestGoalRun.kt tests/TestSurvey.kt | sort) ]] || { echo "Danh sách test trong test-main.sh chưa khớp"; exit 1; }
[[ $# -gt 0 ]] && groups=("$*")
pids=(); for g in "${groups[@]}"; do shard $g & pids+=($!); done
bad=0; for p in "${pids[@]}"; do wait "$p" || bad=1; done
rm -rf "$o"; exit $bad
