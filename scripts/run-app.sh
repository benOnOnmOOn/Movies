#!/usr/bin/env bash
# Builds, installs and launches the app, booting the slim emulator first if nothing is connected.
# Saves a screenshot of the running app to app-screenshot.png.
# Usage: scripts/run-app.sh [app|app-lite]
set -euo pipefail

cd "$(dirname "$0")/.."

MODULE="${1:-app}"
AVD_NAME="${AVD_NAME:-Movies_API_35}"

if [ -z "$(adb devices | sed -n '2,$p' | grep -w device)" ]; then
    avdslim start "$AVD_NAME" --ram="${AVD_RAM:-2048}"
fi

./gradlew ":${MODULE}:installDebug"
adb shell am start -W -n com.bz.movies/.presentation.MainActivity
sleep "${SCREENSHOT_DELAY:-10}"
adb exec-out screencap -p > app-screenshot.png
echo "Screenshot: app-screenshot.png"
