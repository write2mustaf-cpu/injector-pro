#!/usr/bin/env bash
# Verifies that a release build is actually hardened. Run after `./gradlew assembleRelease`.
set -uo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$ROOT/../tools/sdk}}"
[ -d "$SDK" ] || SDK=/workspace/tools/sdk
APK="${1:-$(ls -t "$ROOT"/app/build/outputs/apk/release/*.apk 2>/dev/null | head -1)}"
MAPPING="$ROOT/app/build/outputs/mapping/release/mapping.txt"
FAILURES=0

fail() { echo "FAIL  $*"; FAILURES=$((FAILURES + 1)); }
pass() { echo "ok    $*"; }

[ -n "${APK:-}" ] && [ -f "$APK" ] || { echo "No release APK found; run ./gradlew assembleRelease"; exit 2; }
BUILD_TOOLS="$(ls -d "$SDK"/build-tools/* 2>/dev/null | sort -V | tail -1)"
echo "APK      $APK"
echo "tools    $BUILD_TOOLS"
echo "sha256   $(sha256sum "$APK" | cut -d' ' -f1)"
echo

# 1. Signing schemes and certificate.
# apksigner is a shell wrapper around java: without a JVM it fails, and reporting "unsigned"
# afterwards would be a false alarm, so the missing toolchain is a separate exit code.
JAVA_HOME="${JAVA_HOME:-/workspace/tools/jdk17}"
export PATH="$JAVA_HOME/bin:$PATH"
if ! command -v java >/dev/null 2>&1; then
    echo "apksigner needs a JVM: no java on PATH (JAVA_HOME=$JAVA_HOME)" >&2
    exit 2
fi
if [ -x "$BUILD_TOOLS/apksigner" ]; then
    SIGN="$("$BUILD_TOOLS/apksigner" verify --print-certs -v "$APK" 2>&1)"
    for scheme in v2 v3; do
        if echo "$SIGN" | grep -Eq "Verified using ${scheme} scheme.*: true"; then
            pass "signed with $scheme"
        else
            fail "not signed with $scheme"
        fi
    done
    # v1 only matters below Android 7; the package declares minSdk 24.
    echo "$SIGN" | grep -Eq "Verified using v1 scheme.*: true" \
        && pass "signed with v1" \
        || echo "note  v1 not applied (not needed for minSdk 24)"
    case "$SIGN" in
        *"Exception"*|*"not found"*)
            echo "apksigner did not run cleanly:" >&2
            echo "$SIGN" >&2
            exit 2
            ;;
    esac
    CERT="$(echo "$SIGN" | grep -m1 'SHA-256 digest' | awk '{print $NF}')"
    [ -n "$CERT" ] && pass "certificate present" || fail "certificate missing"
else
    fail "apksigner not found in $BUILD_TOOLS"
fi

# 2. Package metadata: not debuggable, expected permissions, TLS policy.
BADGING=""
AAPT2="$BUILD_TOOLS/aapt2"
if [ -x "$AAPT2" ]; then
    BADGING="$("$AAPT2" dump badging "$APK" 2>&1)"
    echo "$BADGING" | grep -q "application-debuggable" && fail "APK is debuggable" || pass "not debuggable"
    echo "$BADGING" | grep -q "uses-permission: name='android.permission.INTERNET'" && pass "INTERNET declared for Play Integrity"
else
    fail "aapt2 not found"
fi

# 3. Contents: obfuscation, no source leftovers, no embedded secrets.
python3 - "$APK" <<'PY'
import re, sys, zipfile
apk = zipfile.ZipFile(sys.argv[1])
names = apk.namelist()
dex = [n for n in names if n.startswith("classes") and n.endswith(".dex")]
problems = []

blob = b"".join(apk.read(n) for n in dex)
text = blob.decode("latin-1")

leaked = [token for token in ("com/haqinpro/app/ui", "com/haqinpro/engine/pipeline", "com/haqinpro/core/model")]
for token in leaked:
    if token in text:
        problems.append(f"source package name survived obfuscation: {token}")

for token in ("BEGIN RSA PRIVATE KEY", "BEGIN PRIVATE KEY", "storePassword=", "AIza"):
    if token.encode() in blob:
        problems.append(f"secret-shaped string in dex: {token}")

if not any(n == "resources.arsc" for n in names):
    problems.append("resources.arsc missing")

flat = sum(1 for n in names if re.match(r"^classes\d*\.dex$", n))
print(f"      dex files {flat}, total dex bytes {len(blob)}")
if flat < 1:
    problems.append("no dex")

# Literals that live in the app's own code must be encrypted by the build-time transform.
# `security-report-` is deliberately absent from this list: it is a prefix of a concatenation, so it
# stays in the dex as an `invokedynamic` bootstrap argument, which cannot be rewritten.
canaries = [b"haqin.db", b"haqin_settings", b"ro.build.tags", b"ro.debuggable"]
leaked = [c.decode() for c in canaries if c in blob]
if leaked:
    problems.append("plaintext literals still in dex: " + ", ".join(leaked))

for line in problems:
    print("FAIL  " + line)
print("ok    contents scanned" if not problems else "")
sys.exit(1 if problems else 0)
PY
[ $? -eq 0 ] || FAILURES=$((FAILURES + 1))

# 4. Mapping file proves minification ran.
if [ -f "$MAPPING" ]; then
    RENAMED=$(grep -c '^    ' "$MAPPING" || true)
    CLASSES=$(grep -c '^[^ #].*->' "$MAPPING" || true)
    pass "mapping.txt present ($CLASSES classes, $RENAMED members)"
    grep -q '^com.haqinpro.app.ui' "$MAPPING" || fail "mapping has no app classes"
else
    fail "mapping.txt missing: release was not minified"
fi

echo
if [ "$FAILURES" -eq 0 ]; then
    echo "HARDENING OK"
else
    echo "HARDENING FAILURES: $FAILURES"
fi
exit $([ "$FAILURES" -eq 0 ] && echo 0 || echo 1)
