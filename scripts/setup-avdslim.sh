#!/usr/bin/env bash
# Installs avdslim, creates a slim AVD for this project and wraps the SDK emulator
# so Android Studio launches it slimmed.
# Usage: scripts/setup-avdslim.sh [--bake]
set -euo pipefail

AVDSLIM_VERSION="v1.0.17"
API_LEVEL="${API_LEVEL:-35}"
AVD_NAME="${AVD_NAME:-Movies_API_${API_LEVEL}}"
AVD_RAM="${AVD_RAM:-2048}"

if [ -z "${ANDROID_HOME:-}" ]; then
    for candidate in "$HOME/Library/Android/sdk" "$HOME/Android/Sdk"; do
        [ -d "$candidate" ] && export ANDROID_HOME="$candidate" && break
    done
fi
if [ -z "${ANDROID_HOME:-}" ] || [ ! -d "$ANDROID_HOME" ]; then
    echo "Android SDK not found, set ANDROID_HOME" >&2
    exit 1
fi

sdkmanager="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
if [ ! -x "$sdkmanager" ]; then
    echo "Install 'Android SDK Command-line Tools (latest)' in Android Studio SDK Manager first" >&2
    exit 1
fi

if ! command -v avdslim > /dev/null; then
    if command -v brew > /dev/null; then
        brew tap kdbhalala/avdslim https://github.com/kdbhalala/avdslim.git
        brew install avdslim
    else
        curl -fsSL "https://raw.githubusercontent.com/kdbhalala/avdslim/${AVDSLIM_VERSION}/install.sh" | bash
        export PATH="$HOME/.local/bin:$PATH"
    fi
fi
avdslim version

case "$(uname -m)" in
    arm64 | aarch64) abi="arm64-v8a" ;;
    *) abi="x86_64" ;;
esac
"$sdkmanager" --install "emulator" "platform-tools" "system-images;android-${API_LEVEL};google_apis;${abi}"

if avdslim list 2> /dev/null | grep -qw "$AVD_NAME"; then
    echo "AVD $AVD_NAME already exists"
else
    avdslim create "$AVD_NAME" --api="$API_LEVEL" --device=pixel_6 --ram="$AVD_RAM"
fi

avdslim install-shim --ram="$AVD_RAM"

if [ "${1:-}" = "--bake" ]; then
    avdslim bake "$AVD_NAME"
fi

avdslim doctor
echo
echo "Done. Restart Android Studio, pick '$AVD_NAME' in Device Manager and press Run."
echo "After Android Studio updates the emulator, run this script again (it re-installs the shim)."
