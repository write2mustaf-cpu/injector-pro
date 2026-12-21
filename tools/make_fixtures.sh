#!/usr/bin/env bash
# Builds the fixture APKs used by the engine tests (requires Android SDK build-tools).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="${ANDROID_HOME:-$(grep sdk.dir "$ROOT/local.properties" | cut -d= -f2)}"
BT="$SDK/build-tools/35.0.0"
AJAR="$SDK/platforms/android-35/android.jar"
JAVA="${JAVA_HOME:-/usr/lib/jvm/java-17-openjdk-amd64}/bin"
# apksigner is a shell wrapper that needs java on PATH.
export PATH="$JAVA:$PATH"
OUT="$ROOT/build/fixtures"
mkdir -p "$OUT/classes" "$OUT/dex"
"$JAVA/javac" -source 8 -target 8 -bootclasspath "$AJAR" -d "$OUT/classes" $(find "$ROOT/fixtures/src" -name '*.java')
"$JAVA/java" -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --min-api 24 --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')
"$BT/aapt2" link -o "$OUT/base.apk" --manifest "$ROOT/fixtures/AndroidManifest.xml" -I "$AJAR" --min-sdk-version 24 --target-sdk-version 35
# A genuine split pair (base + density config) for the split-container tests.
mkdir -p "$OUT/split"
"$BT/aapt2" link -o "$OUT/split/base.apk" --manifest "$ROOT/fixtures/AndroidManifest.xml" -I "$AJAR" \
  --min-sdk-version 24 --target-sdk-version 35 --split "$OUT/split/config.xxhdpi.apk:xxhdpi"
# Obfuscated, release-shaped fixture: R8 renames BaseActivity to a short name and strips the
# helper, so the injector has to follow the real superclass chain instead of class names.
mkdir -p "$OUT/r8"
"$JAVA/java" -cp "$BT/lib/d8.jar" com.android.tools.r8.R8 --release --min-api 24 --lib "$AJAR" \
  --pg-conf "$ROOT/fixtures/proguard-obfuscated.pro" --output "$OUT/r8" \
  $(find "$OUT/classes" -name '*.class')
"$BT/aapt2" link -o "$OUT/obf-base.apk" --manifest "$ROOT/fixtures/AndroidManifestObfuscated.xml" \
  -I "$AJAR" --min-sdk-version 24 --target-sdk-version 35
# Kotlin fixture: the dex comes from the :fixtures-kotlin module (R8-minified stdlib + activity).
"$ROOT/gradlew" -q --console=plain :fixtures-kotlin:dexFixture
"$BT/aapt2" link -o "$OUT/kotlin-base.apk" --manifest "$ROOT/fixtures/AndroidManifestKotlin.xml" \
  -I "$AJAR" --min-sdk-version 24 --target-sdk-version 35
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
obf = os.path.join(out, "fixture-obfuscated-unsigned.apk")
shutil.copyfile(os.path.join(out, "obf-base.apk"), obf)
with zipfile.ZipFile(obf, "a", zipfile.ZIP_DEFLATED) as z:
    z.write(os.path.join(out, "r8", "classes.dex"), "classes.dex")
kt = os.path.join(out, "fixture-kotlin-unsigned.apk")
shutil.copyfile(os.path.join(out, "kotlin-base.apk"), kt)
with zipfile.ZipFile(kt, "a", zipfile.ZIP_DEFLATED) as z:
    z.write(os.path.join(out, "..", "..", "fixtures-kotlin", "build", "dex", "classes.dex"), "classes.dex")
print("packed", dst, "and", split_dst, "and", obf, "and", kt)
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
"$BT/zipalign" -f -p 4096 "$OUT/fixture-obfuscated-unsigned.apk" "$OUT/fixture-obfuscated-aligned.apk"
"$BT/apksigner" sign --ks "$OUT/debug.keystore" --ks-pass pass:android --key-pass pass:android \
  --ks-key-alias debug --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --out "$OUT/fixture-obfuscated.apk" "$OUT/fixture-obfuscated-aligned.apk"
cp "$OUT/fixture-obfuscated.apk" "$ROOT/engine/src/test/resources/fixtures/fixture-obfuscated.apk"
"$BT/zipalign" -f -p 4096 "$OUT/fixture-kotlin-unsigned.apk" "$OUT/fixture-kotlin-aligned.apk"
"$BT/apksigner" sign --ks "$OUT/debug.keystore" --ks-pass pass:android --key-pass pass:android \
  --ks-key-alias debug --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --out "$OUT/fixture-kotlin.apk" "$OUT/fixture-kotlin-aligned.apk"
cp "$OUT/fixture-kotlin.apk" "$ROOT/engine/src/test/resources/fixtures/fixture-kotlin.apk"
ls -la "$ROOT/engine/src/test/resources/fixtures/"
