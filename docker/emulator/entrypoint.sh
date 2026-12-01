#!/usr/bin/env bash
# Boots the slimmed emulator, runs the given command against it, then stops the emulator.
set -uo pipefail

if [ ! -w /dev/kvm ]; then
    echo "/dev/kvm is not available, start the container with --device /dev/kvm" >&2
    exit 1
fi

adb start-server > /dev/null
avdslim start "${AVD_NAME}" --headless --no-anim --ram="${AVD_RAM:-2048}" || exit 1
adb wait-for-device
until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = "1" ]; do sleep 2; done
adb shell input keyevent 82 > /dev/null 2>&1

"$@"
status=$?

adb emu kill > /dev/null 2>&1
exit $status
