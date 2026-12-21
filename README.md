<div align="center">

<img src="docs/brand/banner.png" alt="حاقن برو — استوديو الحقن داخل تطبيقات أندرويد" width="100%">

# حاقن برو · Injector Pro

**استوديو أندرويد محلي لحقن دايلوك أو زر عائم داخل تطبيق تملكه، ثم إعادة بناء الحزمة وتوقيعها والتحقق منها وتثبيتها — كل ذلك على الجهاز، دون إنترنت ودون أدوات خارجية.**

[![Build Status](https://github.com/write2mustaf-cpu/injector-pro/actions/workflows/build.yml/badge.svg)](https://github.com/write2mustaf-cpu/injector-pro/actions/workflows/build.yml)
[![Tests](https://github.com/write2mustaf-cpu/injector-pro/actions/workflows/tests.yml/badge.svg)](https://github.com/write2mustaf-cpu/injector-pro/actions/workflows/tests.yml)
[![Android Lint](https://github.com/write2mustaf-cpu/injector-pro/actions/workflows/lint.yml/badge.svg)](https://github.com/write2mustaf-cpu/injector-pro/actions/workflows/lint.yml)
[![Code Quality](https://github.com/write2mustaf-cpu/injector-pro/actions/workflows/quality.yml/badge.svg)](https://github.com/write2mustaf-cpu/injector-pro/actions/workflows/quality.yml)
[![Latest Release](https://img.shields.io/github/v/release/write2mustaf-cpu/injector-pro?label=release&color=D9733B)](https://github.com/write2mustaf-cpu/injector-pro/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/write2mustaf-cpu/injector-pro/total?label=downloads&color=7A8A4A)](https://github.com/write2mustaf-cpu/injector-pro/releases)
[![License](https://img.shields.io/badge/license-Apache--2.0-2B2118)](LICENSE)

[التحميل](#2-التحميل) · [المميزات](#3-المميزات) · [لقطات الشاشة](#4-لقطات-الشاشة) · [البناء](#6-البناء-من-المصدر) · [المعمارية](docs/ARCHITECTURE.md) · [الأسئلة الشائعة](docs/FAQ.md) · [English](#english)

</div>

---

> **حدود الاستخدام:** الأداة مخصّصة لتعديل تطبيق **تملكه أو لديك إذن صريح بتعديله**. لا توفّر أي وسيلة لتجاوز التراخيص أو الحمايات أو إخفاء سلوك عن المستخدم، ولا تجمع أي بيانات. شاشة موافقة إلزامية تظهر عند أول تشغيل.

## المحتويات

| # | القسم | # | القسم |
|---|---|---|---|
| 1 | [نبذة](#1-نبذة) | 6 | [البناء من المصدر](#6-البناء-من-المصدر) |
| 2 | [التحميل](#2-التحميل) | 7 | [المعمارية](#7-المعمارية) |
| 3 | [المميزات](#3-المميزات) | 8 | [الاختبارات والجودة](#8-الاختبارات-والجودة) |
| 4 | [لقطات الشاشة](#4-لقطات-الشاشة) | 9 | [الأسئلة الشائعة](#9-الأسئلة-الشائعة) |
| 5 | [التثبيت والاستخدام](#5-التثبيت-والاستخدام) | 10 | [الدعم والمساهمة](#10-الدعم-والمساهمة) |

## 1. نبذة

«حاقن برو» تطبيق أندرويد أصلي (Kotlin + Compose، بلا WebView) يعمل بالكامل على الجهاز. تختار تطبيقاً مثبتاً أو ملف `APK/APKS/XAPK/AAB`، فيحلّله، ثم تصمّم دايلوك أو زراً عائماً أو شاشة قفل، ويُحقن الكود داخل الحزمة، ويعاد بناؤها وتوقيعها والتحقق منها وتثبيتها.

```text
اختيار → فك الحزمة → تحليل → ضبط → حقن → بناء → محاذاة → توقيع → تحقق → تثبيت
   ✔        ✔          ✔       ✔      ✔       ✔        ✔         ✔        ✔        ✔
```

كل انتقال في هذا الخط يُسجَّل في قاعدة بيانات محلية، فإن فشل انتقال بقيت الحالة السابقة سليمة، ويمكن الاستئناف دون إعادة العمل من البداية.

## 2. التحميل

| الملف | الإصدار | الحجم | البصمة SHA-256 | ملاحظة |
|---|---|---|---|---|
| [`HaqinPro-2.7.0-release.apk`](dist/HaqinPro-2.7.0-release.apk) | 2.7.0 (18) | 3.6 م.ب | `7e0b1af33b19e92a813a9c15812ef286377aad4f61a099e51098dbb088217e4e` | **المفضّل** — R8، موقّع v1+v2+v3 |
| [`HaqinPro-2.7.0-debug.apk`](dist/HaqinPro-2.7.0-debug.apk) | 2.7.0 (18) | 23.0 م.ب | `2da824d3fb486852522e67cc2ebde46a1247c06314dca4f13ad2ac09273635bc` | بلا تصغير، للتشخيص |

- **التوافق:** Android 7.0+ (minSdk 24) · targetSdk 35.
- **الموقع:** https://write2mustaf-cpu.github.io/injector-pro/ — صفحة تنزيل عربية على GitHub Pages (المصدر: [`index.html`](index.html)).
- **أحدث إصدار على GitHub:** [Releases](https://github.com/write2mustaf-cpu/injector-pro/releases/latest) — الملف المرفق هناك يُبنى في CI من نفس الوسم بنفس المفتاح، وبصمته منشورة مع الإصدار في `SHA256SUMS.txt` (مُتحقَّق منها بـ `apksigner`: v1 + v2 + v3).

```bash
sha256sum HaqinPro-2.7.0-release.apk
# 7e0b1af33b19e92a813a9c15812ef286377aad4f61a099e51098dbb088217e4e
```

> الحزمة موقّعة بمخططات **v1 + v2 + v3** ومُتحقَّق منها بـ `apksigner verify` قبل النشر:
> `Verified using v1 scheme: true · v2: true · v3: true`. لا يوجد أي توقيع تجريبي غير موثّق.
>
> **مفتاح البناء ثابت ومُودَع في المستودع** (`keystore/haqin-build.p12`، alias `haqin`) حتى يخرج
> كل إصدار بنفس الشهادة (`SHA-256: f11bb290…1c5df5`) فيعمل التحديث فوق النسخة المثبتة بلا حذف.
> إن أردت مفتاحك الخاص: أنشئ `keystore.properties` بمفاتيح `storeFile/storePassword/keyAlias/keyPassword`.
> **تنبيه:** إصدار 1.1.0 وُقّع بمفتاح مؤقت مختلف، فمن ثبّته يحتاج حذفه مرة واحدة قبل تثبيت 1.1.1 أو أحدث.

## 3. المميزات

| المجال | ما تحصل عليه |
|---|---|
| **تحليل مبكر** | اسم الحزمة، الإصدار، min/targetSdk، عدد methods في كل dex، ABIs، الصلاحيات، الـ splits، الـ Application class، وكل الـ Activities مع تمييز الـ Launcher ونوعها (Activity / AppCompat / FragmentActivity / ComponentActivity / Compose) |
| **كاشف عوائق** | حمايات معروفة (تشفير dex، تحقق توقيع، packer)، تطبيق ضخم، نقص مساحة — مع تحذير واضح واقتراح بديل بدل الفشل الصامت، وتقدير ثقة لكل نقطة حقن |
| **حزم مقسّمة** | تُكتشف من بنية الأرشيف لا من الامتداد: `.apks`/`.xapk`/`.apk` مُعاد التسمية كلها تُقرأ صحيحاً؛ الحزمة المقسّمة تُرفض برمز `SPLIT_APK` مع أمر `bundletool --mode=universal` الجاهز بدل إنتاج حزمة لا تُثبَّت |
| **مكتبات أصلية** | تُحفظ STORED ومحاذاة 4KB/16KB، و`extractNativeLibs` يبقى كما هو — مُختبَر على مكتبات ELF حقيقية لمعماريتَي arm64-v8a وarmeabi-v7a |
| **حقن الدايلوك** | عند فتح Activity محددة، عند فتح التطبيق، عند الخروج أو الرجوع، وبشروط: كل مرة، أول مرة، كل N مرات، مرة لكل إصدار، بعد تأخير X ثانية |
| **تخصيص كامل** | عنوان ونص متعدد الأسطر (عربي/إنجليزي + روابط)، أيقونة أو صورة، ألوان الخلفية والنص والأزرار، الحواف والظل وحجم الخط، حتى 3 أزرار، قابل للإغلاق، وخانة «لا تعرض مجدداً» |
| **إجراءات الأزرار** | إغلاق، فتح رابط، تيليجرام، واتساب، مشاركة، تقييم التطبيق، فتح Activity محددة، إغلاق التطبيق — مع سلاسل أحداث متعددة لكل زر |
| **حقن الزر** | ثلاثة مواضع تعمل فعلياً: زر عائم قابل للسحب يتذكر موضعه، زر حقيقي داخل الواجهة بعرض الشاشة، أو عنصر في قائمة النقاط الثلاث؛ بتخصيص الشكل واللون والأيقونة والنص والشفافية |
| **تعديل دفعة** | تحديد عدة مشاريع وتشغيل خط المعالجة كاملاً عليها بالتتابع، بشاشة تقدم لكل عنصر؛ فشل عنصر لا يوقف البقية، والإيقاف يحترم العنصر الجاري |
| **شاشة قفل** | قفل رقمي أو بكلمة سر (PBKDF2-SHA1، 120 ألف دورة، ملح عشوائي) مع حد محاولات — نفس الخوارزمية في المحرر والحمولة |
| **قوالب** | ترحيب، إعلان تحديث، شكر، تنبيه، دعم/قناة + قوالب المستخدم، وتصدير/استيراد JSON |
| **معاينة حية** | مطابقة للنتيجة الحقيقية داخل إطار هاتف، مبنية من نفس مكوّنات المحرك — بما فيها الصورة العلوية |
| **زر واحد موحّد** | مكوّن `HaqinButton` واحد لكل الشاشات: 52dp، حواف دائرية كاملة، سطر واحد بحذف تلقائي، خمس حالات (أساسي/ثانوي/ملوّن/شفاف/خطر)، وشرائح وتبويبات وأزرار أيقونات بنفس المقاس |
| **رجوع آمن** | نسخة `original.apk` تُحفظ تلقائياً لكل مشروع، وزر «استعادة النسخة الأصلية» يعيد تثبيت ما قبل التعديل |
| **موثوقية** | سلسلة محاولات تلقائية لكل مرحلة، بناء بتغليف ZIP مباشر (بلا aapt2)، محاذاة 4KB/16KB، توقيع v1+v2+v3، فحص ZIP + `getPackageArchiveInfo` قبل التسليم |
| **تثبيت ذكي** | PackageInstaller مع رسالة عربية وحل لكل رمز فشل (تعارض توقيع، مساحة، ABI، SDK، Play Protect، مصادر غير معروفة)، وتثبيت صامت اختياري عبر Shizuku أو الجذر مع تحقق فعلي من الإصدار بعد التثبيت |
| **أمان** | نسخة احتياطية تلقائية قبل كل تعديل + زر تراجع، مفاتيح في Android Keystore، تصدير/استيراد JKS/PKCS12، ومعالجة تدفقية للحزم أكبر من 500 م.ب |
| **سجل شفاف** | سجل مباشر لكل مرحلة (وقت، أمر، ناتج، سبب) قابل للنسخ، أخطاء مصنّفة بكود داخلي ورسالة بشرية وحل، وزر «تقرير مشكلة» يُصدّر ملفاً منقّحاً من المسارات وعناوين البريد والشبكة — بلا أي إرسال تلقائي |

## 4. لقطات الشاشة

<div align="center">

| الترحيب والموافقة | الرئيسية | معاينة الحقن | استوديو الحقن |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/01-consent.png" width="210"> | <img src="docs/screenshots/02-home.png" width="210"> | <img src="docs/screenshots/03-dialog-preview.png" width="210"> | <img src="docs/screenshots/04-studio.png" width="210"> |

| الإعدادات | المشاريع | اختيار التطبيق | المساعدة |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/05-settings.png" width="210"> | <img src="docs/screenshots/06-projects.png" width="210"> | <img src="docs/screenshots/08-picker.png" width="210"> | <img src="docs/screenshots/07-help.png" width="210"> |

</div>

> اللقطات **حقيقية** ومُولَّدة من كود الواجهة نفسه عبر `ScreenshotTest` (Robolectric + Compose) في كل تشغيل لـ CI، فلا يمكن أن تتقادم.

## 5. التثبيت والاستخدام

1. نزّل `HaqinPro-2.7.0-release.apk` وتحقّق من البصمة، ثم ثبّته (قد تحتاج إلى تمكين «تثبيت من مصادر غير معروفة»).
2. اقبل شاشة الاستخدام العادلة عند أول تشغيل.
3. اختر التطبيق من «المثبتة» أو من ملف على الجهاز.
4. راجع التحليل والعوائق، ثم صمّم الدايلوك أو الزر في الاستوديو.
5. اضغط **ابنِ الآن**، وانتظر المراحل حتى التثبيت.
6. عند تعارض التوقيع يعرض التطبيق زر «حذف الأصلي ثم تثبيت المعدّل» مع تحذير فقدان البيانات.

### تعديل دفعة

من شاشة **المشاريع** اضغط «تحديد» ثم اختر مشروعين أو أكثر، وستفتح شاشة الدفعة التي تنفّذ
لكل مشروع مراحله كاملة بإعداداته المحفوظة. كل صف يعرض حالته وسببه عند الفشل، وزر الإيقاف
يوقف ما بعد العنصر الجاري فقط حتى لا تُترك حزمة نصف مبنية.

### تثبيت صامت (اختياري)

من **الإعدادات ← المحرك المتقدم ← تثبيت صامت**:
- مع **Shizuku**: يظهر «Shizuku مثبّت — امنح الإذن» ثم زر الطلب؛ بعد الموافقة يصبح «جاهز عبر Shizuku».
- مع **الجذر**: يُفحص `su -c id` تلقائياً ويظهر «جاهز عبر الجذر».
- بلا أي منهما: يبقى الخيار معطّلاً عملياً ويعود التطبيق لمثبّت النظام بدل الفشل.

الحزمة تُدفع إلى `pm install -r -d` عبر stdin (مساحة التطبيق الخاصة غير مقروءة من صدفة)،
ولا يُعلن النجاح إلا بعد قراءة الإصدار المثبّت من مدير الحزم.

## 6. البناء من المصدر

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_SDK_ROOT=/path/to/android-sdk   # platform 35 + build-tools 35.0.0

./gradlew assembleDebug            # حزمة التطبيق
./gradlew testDebugUnitTest        # اختبارات الوحدات
./gradlew lintDebug                # فحص Lint (التحذيرات تُعامل كأخطاء)
./gradlew qualityCheck             # بوابة نظافة المصادر
```

- `minSdk 24`، `targetSdk 35`، Kotlin 2.1، AGP 8.9، Gradle 8.13.
- أدوات aapt2/zipalign **غير مطلوبة**: البناء بتغليف ZIP مباشر + `apksig` + `dexlib2`.
- `:payload` يُترجم إلى dex عند البناء ويُدمج في `:app` كأصل (`assets/payload.dex`).
- التفاصيل الكاملة وخيارات الاختبار في [`docs/BUILDING.md`](docs/BUILDING.md).

## 7. المعمارية

| الوحدة | المسؤولية |
|---|---|
| `:core` | النماذج، الأخطاء المصنّفة، أدوات الإدخال/الإخراج، تعمية كلمات السر |
| `:payload` | حمولة Java مستقلة (بلا Kotlin/AndroidX) تُترجم إلى dex وتُحقن في الهدف |
| `:engine` | Unpack / Analyze / Inject / Build / Align / Sign / Verify / Install |
| `:app` | واجهة Compose، التنقل، ViewModels، Room، DataStore، WorkManager |

مبدأ الحقن: dex مستقل جديد يحمل الحمولة، ولا يُلمس dex الأصلي إلا بسطر واحد بعد `super.onCreate(...)`:

```smali
invoke-static {p0}, Lx/h0123456789abcdef/inj/Hook;->run(Landroid/app/Activity;)V
```

الحمولة تتحقق من `isFinishing`/`isDestroyed`، وتعمل على `runOnUiThread`، وتلتقط كل `Throwable`، فلا يُسقط فشلُ الدايلوك التطبيقَ أبداً. التفاصيل الكاملة في [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md).

## 8. الاختبارات والجودة

| المسار | ماذا يفعل |
|---|---|
| [`build.yml`](.github/workflows/build.yml) | يبني `assembleDebug` ويرفع الحزمة كأثر (artifact) |
| [`tests.yml`](.github/workflows/tests.yml) | يشغّل اختبارات `:core` و`:engine` و`:app` (JVM + Robolectric) |
| [`lint.yml`](.github/workflows/lint.yml) | Android Lint لكل الوحدات مع `warningsAsErrors` |
| [`quality.yml`](.github/workflows/quality.yml) | بوابة نظافة الكود: لا TODO/FIXME، لا WebView، لا استثناءات مكتومة |
| [`release.yml`](.github/workflows/release.yml) | عند وسم `v*`: يبني، يوقّع، يتحقق، ويصدر Release مع البصمة |

```bash
./gradlew testDebugUnitTest lintDebug qualityCheck    # 108 اختباراً + Lint + بوابة المصادر
```

### ما تُختبَر عليه الأصول فعلياً

`tools/make_fixtures.sh` يولّد كل الأصول من المصدر في `fixtures/`، فلا شيء يدوي:

| الأصل | ما يثبته |
|---|---|
| `fixture.apk` | تطبيق Java بسيط + 3 شاشات + مكتبتا ELF حقيقيتان (`extractNativeLibs=false`) |
| `fixture-splits.apks` | زوج أجزاء حقيقي من `aapt2 --split` (base + xxhdpi) لمسار الحزم المقسّمة |
| `fixture-obfuscated.apk` | **R8 مموّه**: `BaseActivity` صار `La;` والحزمة المساعدة حُذفت وdebug info مُزال — الاختبار يثبت أن الحقن يتبع السلسلة الحقيقية فيولّد `invoke-super La;->onCreate` |
| `fixture-kotlin.apk` | **Kotlin مصغّر بـ R8**: `by lazy`، حقل lambda، `data class` (`copy$default`)، companion — الاختبار يثبت أن الحقن **يُدخل سطراً واحداً فقط** ويُبقي كل تعليمة أصلية بترتيبها |
| `app-debug.apk` (مبني) | multidex + Kotlin + Compose: اختبار حقن على تطبيق Kotlin حقيقي |

## 9. الأسئلة الشائعة

<details>
<summary><b>هل يحتاج التطبيق إلى إنترنت؟</b></summary>

لا. كل المعالجة محلية، ولا توجد تحليلات أو تتبع.
</details>

<details>
<summary><b>لماذا يظهر تحذير «حماية معروفة»؟</b></summary>

بعض التطبيقات تستخدم تشفير dex أو تحققاً من التوقيع أو packer. التعديل قد لا يعمل عليها؛ يعرض التطبيق التحذير مسبقاً ويقترح الخيار الأنسب بدل أن يفشل بصمت.
</details>

<details>
<summary><b>فشل التثبيت بتعارض التوقيع، ما الحل؟</b></summary>

التطبيق الأصلي موقّع بمفتاح مختلف. استخدم زر «حذف الأصلي ثم تثبيت المعدّل» — مع العلم أن بيانات التطبيق الأصلي ستُفقد. البديل: استخدم نفس مفتاح التوقيع الأصلي من الإعدادات.
</details>

<details>
<summary><b>هل يمكن تعديل تطبيق لا أملكه؟</b></summary>

لا. الأداة مخصّصة للتطبيقات التي تملكها أو لديك إذن صريح بتعديلها، ولا توفّر أي وسيلة لتجاوز التراخيص أو الحمايات.
</details>

المزيد في [`docs/FAQ.md`](docs/FAQ.md).

## 10. الدعم والمساهمة

- **بلّغ عن خطأ:** [نموذج تقرير خطأ](https://github.com/write2mustaf-cpu/injector-pro/issues/new?template=bug_report.yml)
- **اقترح ميزة:** [نموذج اقتراح](https://github.com/write2mustaf-cpu/injector-pro/issues/new?template=feature_request.yml)
- **فشل بناء أو توقيع:** [نموذج فشل بناء](https://github.com/write2mustaf-cpu/injector-pro/issues/new?template=build_failure.yml)
- **فشل تثبيت:** [نموذج فشل تثبيت](https://github.com/write2mustaf-cpu/injector-pro/issues/new?template=install_failure.yml)
- **مشكلة في الحقن:** [نموذج مشكلة حقن](https://github.com/write2mustaf-cpu/injector-pro/issues/new?template=injection_problem.yml)
- **سؤال:** [نموذج سؤال](https://github.com/write2mustaf-cpu/injector-pro/issues/new?template=question.yml)
- **ثغرة أمنية:** راجع [`SECURITY.md`](SECURITY.md) — لا تفتح Issue عاماً.
- **قبل المساهمة:** [`CONTRIBUTING.md`](CONTRIBUTING.md) و[`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md).

---

## English

**Injector Pro** is an on-device Android studio for injecting a dialog, floating button, lock screen or in-app page into an APK you own, then rebuilding, aligning, signing (v1+v2+v3), verifying and installing it — entirely offline, with no external desktop tooling.

- **Pipeline:** `Selected → Unpacked → Analyzed → Configured → Injected → Built → Aligned → Signed → Verified → Installed`, every transition persisted and resumable.
- **Injection:** a dependency-free Java payload is compiled to its own dex, merged as `classesN.dex`, and hooked with a single `invoke-static {p0}, …/Hook;->run(Landroid/app/Activity;)V` after `super.onCreate`. The payload never crashes the host app.
- **Modules:** `:core` (models/errors/io), `:payload` (injected runtime), `:engine` (pipeline), `:app` (Compose UI).
- **Build:** `./gradlew assembleDebug`, `./gradlew testDebugUnitTest lintDebug qualityCheck`. JDK 17, Android SDK 35, no aapt2 required.
- **Download:** [`dist/HaqinPro-2.7.0-release.apk`](dist/HaqinPro-2.7.0-release.apk) — sha256 `7e0b1af33b19e92a813a9c15812ef286377aad4f61a099e51098dbb088217e4e`.

Use it only on apps you own or are explicitly authorised to modify.

## الترخيص

[Apache License 2.0](LICENSE) — © 2026 HaqinPro contributors.

<div align="center">
<img src="docs/brand/logo.png" width="72" alt="HaqinPro logo">

صُنع بعناية لتطبيقاتك أنت.
</div>

---

## حقوق الملكية / Copyright

© 2026 **مصطفى أبو محمد** — جميع الحقوق محفوظة. / All rights reserved.

المطور والمالك الأصلي: **مصطفى أبو محمد**. يُمنع انتحال هوية المطور الأصلي أو إزالة إشعارات
حقوق الملكية أو الادعاء بأن هذا المشروع من تطوير شخص آخر.
الاستخدام يخضع لشروط ملف الترخيص في هذا المستودع. التفاصيل الكاملة في
[COPYRIGHT.md](COPYRIGHT.md).
