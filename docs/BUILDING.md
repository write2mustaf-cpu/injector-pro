# البناء من المصدر · Building

## المتطلبات

| الأداة | الإصدار | ملاحظة |
|---|---|---|
| JDK | 17 | `JAVA_HOME` مضبوط |
| Android SDK | platform 35 + build-tools 35.0.0 | `ANDROID_SDK_ROOT` أو `local.properties` |
| Gradle | 8.13 | عبر الـ wrapper، لا حاجة لتثبيت |

لا تحتاج إلى `aapt2` أو `zipalign` أو `apksigner` على الحاسوب: المحرك يعتمد على `apksig` و`dexlib2` ويعمل على الجهاز.

## أول تشغيل

```bash
git clone https://github.com/write2mustaf-cpu/injector-pro.git
cd injector-pro

cat > local.properties <<PROPS
sdk.dir=/path/to/android-sdk
PROPS

export JAVA_HOME=/path/to/jdk17
./gradlew assembleDebug
```

الناتج: `app/build/outputs/apk/debug/app-debug.apk`.

## الأوامر المتاحة

| الأمر | الوظيفة |
|---|---|
| `./gradlew assembleDebug` | بناء حزمة التطبيق (يترجم `:payload` إلى dex أولاً) |
| `./gradlew test` | اختبارات الوحدات لكل الوحدات |
| `./gradlew testDebugUnitTest` | ما تشغّله CI (نسخة debug) |
| `./gradlew lintDebug` | Android Lint مع `warningsAsErrors` |
| `./gradlew qualityCheck` | بوابة نظافة المصادر (لا TODO/FIXME، لا WebView، لا استثناءات مكتومة) |
| `./gradlew assembleRelease` | نسخة release مصغّرة (R8) — تُوقّع بمفتاح الإصدار إن وُجد وإلا بمفتاح debug |

## توقيع الإصدار

أنشئ `keystore.properties` في الجذر (مستثنى من Git):

```properties
storeFile=release.jks
storePassword=********
keyAlias=haqinpro
keyPassword=********
```

ثم `./gradlew assembleRelease`. بدون هذا الملف تُوقَّع النسخة بمفتاح debug تلقائياً، وهو ما تستخدمه CI.

## الاختبارات الخاصة

| الخاصية | الأثر |
|---|---|
| `-PlargeApkPath=/path/app.apk` | يشغّل `LargeApkInjectionTest` على حزمة كبيرة حقيقية |
| `fixtureApkPath` / `payloadDexPath` | تُضبط تلقائياً بواسطة Gradle من `fixtures/` و`:payload` |

الاختبارات تعمل على JVM (JUnit + Robolectric)، ولا تحتاج جهازاً أو محاكياً. اختبارات الواجهة تُشغَّل على نسخة **debug** فقط، لأن `ComponentActivity` يُعلن في manifest عبر `ui-test-manifest` (اعتمادية debug). `ScreenshotTest` يولّد لقطات الشاشة في `docs/screenshots/` في كل تشغيل.

## ملاحظة عن إصدارات SDK

`compileSdk`/`targetSdk` مثبّتان على 35 عمداً. رفعهما إلى 36 يحتاج Gradle 9 + AGP 9 ومراجعة سلوك
الحافة (edge-to-edge) وخدمات المقدمة على جهاز حقيقي، ولذلك يُصنَّف `OldTargetApi` في `lint.xml`
كـ `informational` مع بقاء كل الفحوصات الأخرى أخطاءً. الترقية مسجّلة كعمل منفصل.

## استكشاف أخطاء البناء

| العرض | الحل |
|---|---|
| `SDK location not found` | أضف `sdk.dir` في `local.properties` |
| `Unsupported class file major version` | استخدم JDK 17 لا 21 ولا 11 |
| `platform 35 not found` | `sdkmanager "platforms;android-35" "build-tools;35.0.0"` |
| `Could not resolve androidx…` | تحقّق من الاتصال بـ `google()` و`mavenCentral()` أول مرة فقط |
| فشل `:payload:dexPayload` | تأكد من وجود `build-tools/35.0.0/d8` |
