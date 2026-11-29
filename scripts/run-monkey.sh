#!/usr/bin/env bash
# Usage: scripts/run-monkey.sh [duration in seconds, default 60]
set -uo pipefail

cd "$(dirname "$0")/.."

DURATION="${1:-60}"
PACKAGE="com.bz.movies"

if [ -z "$(adb devices | sed -n '2,$p' | grep -w device)" ]; then
    echo "No device or emulator connected (check: adb devices)" >&2
    exit 1
fi

./gradlew :app-lite:installDebug || exit 1
adb logcat -c

adb shell monkey -p "$PACKAGE" --ignore-crashes --ignore-timeouts --pct-syskeys 0 --throttle 50 -v 1000000 > monkey.txt 2>&1 &
monkey_pid=$!
sleep "$DURATION"
adb shell pkill -f com.android.commands.monkey > /dev/null 2>&1
kill "$monkey_pid" > /dev/null 2>&1
wait "$monkey_pid" 2> /dev/null

adb logcat -d > monkey-logcat.txt
tail -50 monkey.txt

pattern="// (CRASH|NOT RESPONDING): ${PACKAGE//./\\.} \("
if grep -qE "$pattern" monkey.txt; then
    grep -A40 -E "$pattern" monkey.txt
    exit 1
fi
echo "No crash or ANR in $PACKAGE during ${DURATION}s of monkey"
