#!/usr/bin/env bash
# Thin wrapper so the gate can be run from a checkout or from Gradle.
set -uo pipefail
cd "$(dirname "$0")/.." || exit 1
python3 tools/check_policy.py "$@"
status=$?
[ "$status" -eq 0 ] || exit "$status"
bash tools/sync-demo.sh --check
