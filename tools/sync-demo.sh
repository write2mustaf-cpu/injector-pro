#!/usr/bin/env bash
# The download page has one source: index.html at the repository root (served by GitHub Pages).
# dist/index.html is generated from it for the static-asset deployment, where the APKs sit beside
# the page instead of in dist/.
#
#   tools/sync-demo.sh          rewrite dist/index.html from index.html
#   tools/sync-demo.sh --check  fail when the two have drifted (used by the quality gate)
set -uo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SOURCE="$ROOT/index.html"
TARGET="$ROOT/dist/index.html"

[ -f "$SOURCE" ] || { echo "missing $SOURCE" >&2; exit 2; }

version="$(grep -oP 'val haqinVersionName = "\K[^"]+' "$ROOT/build.gradle.kts")"
[ -n "$version" ] || { echo "cannot read haqinVersionName from build.gradle.kts" >&2; exit 2; }

generated="$(sed 's|href="dist/HaqinPro-|href="HaqinPro-|g' "$SOURCE")"

if [ "${1:-}" = "--check" ]; then
    if [ ! -f "$TARGET" ]; then
        echo "dist/index.html is missing; run tools/sync-demo.sh" >&2
        exit 1
    fi
    if [ "$generated" != "$(cat "$TARGET")" ]; then
        echo "dist/index.html drifted from index.html; run tools/sync-demo.sh" >&2
        exit 1
    fi
    # The tab title and the newest card carry the version; a stale one survives every other check.
    grep -q "<title>[^<]*$version</title>" "$SOURCE" \
        || { echo "index.html <title> does not mention $version; update it" >&2; exit 1; }
    grep -q "HaqinPro-$version-release.apk" "$SOURCE" \
        || { echo "index.html does not offer HaqinPro-$version-release.apk" >&2; exit 1; }
    while read -r apk; do
        [ -f "$ROOT/dist/$apk" ] || { echo "index.html links dist/$apk, which does not exist" >&2; exit 1; }
    done < <(grep -o 'href="dist/HaqinPro[^"]*"' "$SOURCE" | sed 's|href="dist/||; s|"$||')
    echo "ok    dist/index.html matches index.html and every linked APK exists"
    exit 0
fi

printf '%s\n' "$generated" > "$TARGET"
echo "wrote $TARGET"
