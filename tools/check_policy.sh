#!/usr/bin/env bash
# Thin wrapper so the gate can be run from a checkout or from Gradle.
set -uo pipefail
cd "$(dirname "$0")/.." || exit 1
exec python3 tools/check_policy.py "$@"
