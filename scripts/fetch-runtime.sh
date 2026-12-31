#!/usr/bin/env bash
# Lấy Debian, PRoot và model giọng nói từ APK phát hành, rồi giải nén Debian cho test.
set -euo pipefail
apk=$(realpath "${1:-$(dirname "$0")/../releases/PocketPi-0.7.apk}")
. "$(dirname "$0")/env.sh"
unzip -qo "$apk" 'assets/base.gz' 'assets/voice/*.gz' 'assets/voice/*.wasm' 'lib/*' -d app
(cd app && sha256sum -c --quiet ../scripts/checksums/voice.sha256)
[[ -d .runtime ]] || python3 scripts/unpack.py
echo "Đã có runtime"
