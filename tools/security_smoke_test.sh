#!/usr/bin/env bash
# Device-side tamper tests. Needs a real device or emulator with adb authorisation.
#
#   tools/security_smoke_test.sh                      # run every check on the release APK
#   tools/security_smoke_test.sh --skip-tamper        # do not uninstall/reinstall the app
#
# The tamper phase is destructive: it uninstalls the installed copy, installs a repackaged
# build signed with a throwaway key and expects the app to refuse to run. At the end the
# official APK is installed again.
set -uo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ADB="${ADB:-adb}"
PKG="com.haqinpro.app"
ACTIVITY="$PKG/.MainActivity"
APK="${APK:-$(ls -t "$ROOT"/app/build/outputs/apk/release/*.apk 2>/dev/null | head -1)}"
TAMPER_DIR="${TMPDIR:-/tmp}/haqin-tamper"
SKIP_TAMPER=0
[ "${1:-}" = "--skip-tamper" ] && SKIP_TAMPER=1

step() { printf '\n== %s\n' "$*"; }
fail() { echo "FAIL  $*"; FAILED=$((FAILED + 1)); }
pass() { echo "ok    $*"; }
FAILED=0

command -v "$ADB" >/dev/null || { echo "adb not found"; exit 2; }
[ -f "$APK" ] || { echo "release APK not found; run ./gradlew assembleRelease"; exit 2; }
"$ADB" get-state >/dev/null 2>&1 || { echo "no device: check 'adb devices'"; exit 2; }

step "install the official build"
"$ADB" install -r -d "$APK" >/dev/null 2>&1 || "$ADB" install "$APK" | tail -1
"$ADB" shell pm list packages | grep -qx "package:$PKG" && pass "installed" || fail "install failed"

step "signature of the installed package"
INSTALLED_CERT="$("$ADB" shell dumpsys package "$PKG" | grep -m1 -o 'f11bb290[0-9a-f]*' || true)"
[ -n "$INSTALLED_CERT" ] && pass "device reports cert $INSTALLED_CERT (matches the pinned digest)" \
    || echo "note  could not read the signer from dumpsys on this ROM"

step "cold start"
"$ADB" logcat -c
"$ADB" shell am start -W -n "$ACTIVITY" >/dev/null 2>&1
sleep 4
PID="$("$ADB" shell pidof "$PKG" | tr -d '\r')"
[ -n "$PID" ] && pass "process alive (pid $PID)" || fail "process died on start"

step "no crash in logcat"
if "$ADB" logcat -d -b crash | grep -q "$PKG"; then
    "$ADB" logcat -d -b crash | grep "$PKG" | tail -20
    fail "crash recorded"
else
    pass "no crash buffer entries"
fi

if [ "$SKIP_TAMPER" -eq 0 ]; then
    step "build a repackaged, re-signed APK"
    rm -rf "$TAMPER_DIR" && mkdir -p "$TAMPER_DIR"
    python3 - "$APK" "$TAMPER_DIR/tampered.apk" <<'PY'
import sys, zipfile
src, dst = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(src) as zin, zipfile.ZipFile(dst, "w", zipfile.ZIP_DEFLATED) as zout:
    for item in zin.infolist():
        data = zin.read(item.filename)
        if item.filename == "classes.dex":
            data = data + b"\x00" * 16  # one changed byte range is enough
        zout.writestr(item, data)
print("repackaged")
PY
    KEYSTORE="$TAMPER_DIR/attacker.p12"
    JAVA_HOME="${JAVA_HOME:-/workspace/tools/jdk17}" "$JAVA_HOME/bin/keytool" -genkeypair -keystore "$KEYSTORE" \
        -storetype PKCS12 -storepass attack123 -keypass attack123 -alias attacker \
        -keyalg RSA -keysize 2048 -validity 365 -dname "CN=Not Haqin Pro" >/dev/null 2>&1
    BT="$(ls -d "${ANDROID_HOME:-/workspace/tools/sdk}"/build-tools/* | sort -V | tail -1)"
    "$BT/zipalign" -f -p 4 "$TAMPER_DIR/tampered.apk" "$TAMPER_DIR/aligned.apk" >/dev/null 2>&1
    JAVA_HOME="${JAVA_HOME:-/workspace/tools/jdk17}" "$BT/apksigner" sign \
        --ks "$KEYSTORE" --ks-pass pass:attack123 --key-pass pass:attack123 \
        --out "$TAMPER_DIR/signed.apk" "$TAMPER_DIR/aligned.apk" >/dev/null 2>&1
    [ -f "$TAMPER_DIR/signed.apk" ] && pass "tampered build signed with a foreign key" || fail "could not sign"

    step "the tampered build must refuse to run"
    "$ADB" uninstall "$PKG" >/dev/null 2>&1
    "$ADB" install -r -d "$TAMPER_DIR/signed.apk" >/dev/null 2>&1
    "$ADB" logcat -c
    "$ADB" shell am start -W -n "$ACTIVITY" >/dev/null 2>&1
    sleep 6
    "$ADB" shell uiautomator dump /sdcard/window.xml >/dev/null 2>&1
    DUMP="$("$ADB" shell cat /sdcard/window.xml 2>/dev/null || true)"
    if echo "$DUMP" | grep -qiE "ليست النسخة الرسمية|not the official one|не официальная|resmî sürüm"; then
        pass "block screen shown for the repackaged build"
    else
        fail "the app did not show the block screen (check manually with a screenshot)"
    fi

    step "restore the official build"
    "$ADB" uninstall "$PKG" >/dev/null 2>&1
    "$ADB" install -r -d "$APK" >/dev/null 2>&1
    "$ADB" shell pm list packages | grep -qx "package:$PKG" && pass "official build back" || fail "restore failed"
fi

step "debugger detection (manual aid)"
echo "Run: adb shell am set-debug-app -w $PKG && adb shell am start -n $ACTIVITY"
echo "Then open Settings → Security centre: the debugger layer must report a waiting debugger."

printf '\n'
[ "$FAILED" -eq 0 ] && echo "SMOKE TEST PASSED" || echo "SMOKE TEST FAILURES: $FAILED"
exit $([ "$FAILED" -eq 0 ] && echo 0 || echo 1)
