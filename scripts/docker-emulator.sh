#!/usr/bin/env bash
# Runs tests against an avdslim-slimmed emulator inside Docker (Linux host with KVM).
# Usage:
#   scripts/docker-emulator.sh               instrumented tests (scripts/run-ui-tests.sh)
#   scripts/docker-emulator.sh monkey [sec]  monkey test (scripts/run-monkey.sh)
#   scripts/docker-emulator.sh app [module]  build, install and launch the app (scripts/run-app.sh)
#   scripts/docker-emulator.sh shell         interactive shell with the emulator running
set -euo pipefail

cd "$(dirname "$0")/.."

IMAGE="${MOVIES_EMULATOR_IMAGE:-movies-android-emulator}"

if [ ! -e /dev/kvm ]; then
    echo "/dev/kvm not found: the emulator in Docker needs a Linux host with KVM" >&2
    exit 1
fi

docker build -t "$IMAGE" docker/emulator

case "${1:-ui}" in
    ui) cmd=(scripts/run-ui-tests.sh) ;;
    monkey) cmd=(scripts/run-monkey.sh "${2:-60}") ;;
    app) cmd=(scripts/run-app.sh "${2:-app}") ;;
    shell) cmd=(bash) ;;
    *) echo "Unknown command: $1 (expected ui, monkey, app or shell)" >&2; exit 1 ;;
esac

tty_flags=()
[ -t 0 ] && tty_flags=(-it)

local_properties=()
if [ -f local.properties ]; then
    empty="$(mktemp)"
    trap 'rm -f "$empty"' EXIT
    local_properties=(-v "$empty":/workspace/local.properties:ro)
fi

docker run --rm "${tty_flags[@]}" \
    --device /dev/kvm \
    --user "$(id -u):$(id -g)" \
    --group-add "$(stat -c %g /dev/kvm)" \
    -e TMDB_API_KEY -e CURRENCY_API_KEY \
    -v "$PWD":/workspace \
    -v movies-gradle-cache:/home/dev/.gradle \
    "${local_properties[@]}" \
    "$IMAGE" "${cmd[@]}"
