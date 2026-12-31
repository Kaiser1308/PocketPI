# Dùng chung cho các script. Có thể đặt trước biến để dùng bộ công cụ khác.
cd "$(dirname "${BASH_SOURCE[0]}")/.."
TOOLCHAIN=${TOOLCHAIN:-$HOME/.local/share/pocketpi-toolchain}
export TOOLS=${TOOLS:-$TOOLCHAIN/build-tools}
export ANDROID_JAR=${ANDROID_JAR:-$TOOLCHAIN/platform/android.jar}
export KOTLIN=${KOTLIN:-$TOOLCHAIN/kotlinc}
export SSH_JAR=${SSH_JAR:-$TOOLCHAIN/ssh.jar}
