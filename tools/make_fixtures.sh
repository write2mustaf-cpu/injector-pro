#!/usr/bin/env bash
# Builds the fixture APKs used by the engine tests (requires Android SDK build-tools).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="${ANDROID_HOME:-$(grep sdk.dir "$ROOT/local.properties" | cut -d= -f2)}"
BT="$SDK/build-tools/35.0.0"
AJAR="$SDK/platforms/android-35/android.jar"
JAVA="${JAVA_HOME:-/usr/lib/jvm/java-17-openjdk-amd64}/bin"
OUT="$ROOT/build/fixtures"
mkdir -p "$OUT/classes" "$OUT/dex"
"$JAVA/javac" -source 8 -target 8 -bootclasspath "$AJAR" -d "$OUT/classes" $(find "$ROOT/fixtures/src" -name '*.java')
"$JAVA/java" -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --min-api 24 --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')
"$BT/aapt2" link -o "$OUT/base.apk" --manifest "$ROOT/fixtures/AndroidManifest.xml" -I "$AJAR" --min-sdk-version 24 --target-sdk-version 35
# A genuine split pair (base + density config) for the split-container tests.
mkdir -p "$OUT/split"
"$BT/aapt2" link -o "$OUT/split/base.apk" --manifest "$ROOT/fixtures/AndroidManifest.xml" -I "$AJAR" \
  --min-sdk-version 24 --target-sdk-version 35 --split "$OUT/split/config.xxhdpi.apk:xxhdpi"
python3 - "$OUT" "$SDK" <<'PY'
import sys, zipfile, shutil, os
out, sdk = sys.argv[1], sys.argv[2]
src = os.path.join(out, "base.apk")
dst = os.path.join(out, "fixture-unsigned.apk")
shutil.copyfile(src, dst)
# Real ARM shared libraries shipped with build-tools, so the native-library path is
# exercised with genuine ELF files instead of synthetic bytes.
libs = {
    "lib/arm64-v8a/libfixture.so": "arm64-v8a",
    "lib/armeabi-v7a/libfixture.so": "armeabi-v7a",
}
packaged = os.path.join(sdk, "build-tools", "35.0.0", "renderscript", "lib", "packaged")
with zipfile.ZipFile(dst, "a") as z:
    z.write(os.path.join(out, "dex", "classes.dex"), "classes.dex", compress_type=zipfile.ZIP_DEFLATED)
    for entry, abi in libs.items():
        z.write(os.path.join(packaged, abi, "librsjni.so"), entry, compress_type=zipfile.ZIP_STORED)
# Split container: base + one density config split, packed as .apks.
split_dst = os.path.join(out, "fixture-splits.apks")
shutil.copyfile(os.path.join(out, "split", "base.apk"), os.path.join(out, "split", "base-packed.apk"))
with zipfile.ZipFile(os.path.join(out, "split", "base-packed.apk"), "a", zipfile.ZIP_DEFLATED) as z:
    z.write(os.path.join(out, "dex", "classes.dex"), "classes.dex")
with zipfile.ZipFile(split_dst, "w", zipfile.ZIP_DEFLATED) as z:
    z.write(os.path.join(out, "split", "base-packed.apk"), "base.apk")
    z.write(os.path.join(out, "split", "config.xxhdpi.apk"), "config.xxhdpi.apk")
print("packed", dst, "and", split_dst)
PY
if [ ! -f "$OUT/debug.keystore" ]; then
  "$JAVA/keytool" -genkeypair -keystore "$OUT/debug.keystore" -storepass android -keypass android \
    -alias debug -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Fixture" >/dev/null 2>&1
fi
"$BT/zipalign" -f -p 4096 "$OUT/fixture-unsigned.apk" "$OUT/fixture-aligned.apk"
"$BT/apksigner" sign --ks "$OUT/debug.keystore" --ks-pass pass:android --key-pass pass:android \
  --ks-key-alias debug --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --out "$OUT/fixture.apk" "$OUT/fixture-aligned.apk"
"$BT/apksigner" verify --print-certs "$OUT/fixture.apk" | head -3
cp "$OUT/fixture.apk" "$ROOT/engine/src/test/resources/fixtures/fixture.apk"
cp "$OUT/fixture-splits.apks" "$ROOT/engine/src/test/resources/fixtures/fixture-splits.apks"
ls -la "$ROOT/engine/src/test/resources/fixtures/"
