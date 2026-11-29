#!/usr/bin/env bash
set -uo pipefail

cd "$(dirname "$0")/.."

if [ -z "$(adb devices | sed -n '2,$p' | grep -w device)" ]; then
    echo "No device or emulator connected (check: adb devices)" >&2
    exit 1
fi

adb logcat -c
./gradlew :app:connectedDebugAndroidTest :app-lite:connectedDebugAndroidTest :data:database:connectedDebugAndroidTest
status=$?
adb logcat -d > logcat.txt
grep -E "TestRunner|LeakCanary|AndroidRuntime" logcat.txt | tail -300
if grep -q "Crash of app" logcat.txt; then
    echo "App crashed during instrumented tests"
    status=1
fi

echo "Reports: app/build/reports/androidTests, app-lite/build/reports/androidTests, data/database/build/reports/androidTests"
exit $status
