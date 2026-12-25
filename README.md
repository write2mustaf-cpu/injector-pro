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
| [`HaqinPro-3.2.1-release.apk`](dist/HaqinPro-3.2.1-release.apk) | 3.2.1 (30) | 3.4 م.ب | `850ab31a7306ff1f9ef71dded4728383cba05dc94cb00c9edff3e22c376c6c7f` | **المفضّل** — سبب فشل التحقق بالعربية، حكم بـ nonce أحادي الاستخدام |
| [`HaqinPro-3.2.0-release.apk`](dist/HaqinPro-3.2.0-release.apk) | 3.2.0 (29) | 3.4 م.ب | `cef796f901221c51206b9361e3ff162a73bff9200a94f102263df034b03872cf` | إصدار سابق |
| [`HaqinPro-3.1.1-release.apk`](dist/HaqinPro-3.1.1-release.apk) | 3.1.1 (28) | 3.4 م.ب | `d0221ac1a3cf22526bdd10ad7dfea196b7d4393ceb400d384e4f09fb14141f0a` | إصدار سابق |
| [`HaqinPro-3.0.1-release.apk`](dist/HaqinPro-3.0.1-release.apk) | 3.0.1 (27) | 4.0 م.ب | `f9cd971e3c5f540c760b18ac4d68b2cc9bcef0fa63dde473b999625a805b12e8` | إصدار سابق |
| [`HaqinPro-3.0.0-release.apk`](dist/HaqinPro-3.0.0-release.apk) | 3.0.0 (26) | 4.0 م.ب | `b9850a0c363021ac00d9e1137694e87b3a1f2aab5f022d98f075e6cfd72686f1` | إصدار سابق |
| [`HaqinPro-2.9.0-debug.apk`](dist/HaqinPro-2.9.0-debug.apk) | 2.9.0 (25) | 23.9 م.ب | `3c5f19405c183f973df576f85a5c589a0b1bb4816157b860e24b2c4d34943d23` | إصدار سابق، بلا تصغير — للتشخيص |

- **التوافق:** Android 7.0+ (minSdk 24) · targetSdk 35.
- **الموقع:** https://write2mustaf-cpu.github.io/injector-pro/ — صفحة تنزيل عربية على GitHub Pages (المصدر: [`index.html`](index.html)).
- **أحدث إصدار على GitHub:** [Releases](https://github.com/write2mustaf-cpu/injector-pro/releases/latest) — الملف المرفق هناك يُبنى في CI من نفس الوسم بنفس المفتاح، وبصمته منشورة مع الإصدار في `SHA256SUMS.txt`.

```bash
sha256sum HaqinPro-3.2.1-release.apk
# 850ab31a7306ff1f9ef71dded4728383cba05dc94cb00c9edff3e22c376c6c7f
```

> الحزمة موقّعة بـ **v2 + v3** ومُتحقَّق منها بـ `apksigner verify` قبل النشر. وتحمل أيضاً توقيع JAR (v1)
> مُعلَناً تجاوزه عبر `X-Android-APK-Signed: 2, 3`، وهو ما يطلقه Gradle عند minSdk 24 حيث لا يحتاج
> Android إلى v1 أصلاً — لذلك يطبع `apksigner` السطر `Verified using v1 scheme: false` عن قصد، وليس
> بسبب توقيع ناقص. لا يوجد أي توقيع تجريبي غير موثّق.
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

### الاستوديو المتقدم — ستة محرّكات مستقلة

كلها من الرئيسية ← «الاستوديو المتقدم»، وكل عملية فيها تنتهي بملف موقّع ومتحقَّق منه أو بخطأ عربي مع حل.

| المحرّك | ما يفعله فعلاً |
|---|---|
| **الفحص الجنائي** (`Inspector`) | يقرأ manifest وdex (رؤوس + عدد الأصناف والدوال) وABIs والصلاحيات والمكوّنات وكل مدخل ZIP، ويقارن checksum لكل dex، ويستخرج الشهادات، ويصدر تقريراً نصياً قابلاً للمشاركة، مع بحث داخلي |
| **مركز الـ manifest** (`ManifestEditor`) | تعديل AXML ثنائي مباشر بلا aapt2: debuggable، allowBackup، cleartext، largeHeap، legacy storage، extractNativeLibs — بثلاث حالات لكل خاصية (افتراضي/مفعّل/معطّل)، مع معاينة تُظهر قبل/بعد قبل الكتابة |
| **محرر dex** (`DexEditor`) | استعراض الأصناف وسلاسل الوراثة، تفكيك smali لأي صنف، البحث في النصوص، إيجاد الاستدعاءات وإزالتها، وإضافة تسجيل `android.util.Log` داخل دالة — ثم إعادة تجميع وتوقيع تلقائي |
| **الاستنساخ** (`Cloner`) | اسم حزمة جديد + اسم ظاهر + إصدار + أيقونة، مع تحقق من صيغة اسم الحزمة والأيقونة قبل البناء، وينتج نسخة تُثبَّت بجانب الأصل |
| **فحص التوقيع** (`SignatureInspector`) | مخططات v1/v2/v3، الشهادات وتواريخها، ومقارنة صريحة بين موقّع المثبّت وموقّع التحديث قبل محاولة التثبيت |
| **الحماية** (`ProtectionCore`) | أربعة مستويات حقيقية (بلا/أساسي/متوسط/متقدم) وتدقيق يقرأ الحزمة ويؤكد ما تحمله: تشفير الإعدادات وبصمة التوقيع |

**مستويات الحماية وما تفعله تقنياً:** عند `STANDARD` تُكتب إعدادات الحمولة داخل `meta-data` بصيغة
`~2:` = Base64(nonce 8 بايت ‖ نص مشفّر)، حيث يُشتق التيار من `SHA-256(اسم الحزمة ‖ nonce ‖ عدّاد)`
بأسلوب counter mode، والحمولة تفكّها في `Hook.decodeConfig`. التيار مشتق لا متكرر لأن مفتاح XOR
بسيط كان يسرّب النص كلما تشابهت أسماء الحزم أو تكرّر المفتاح؛ كل بناء يستخدم nonce جديداً فتُختلف
النتيجة مع بقاء النص الأصلي. الصيغة القديمة (`~` مفردة) ما تزال تُقرأ للتوافق مع حزم بُنيت قبل 2.8.1.
عند `HARDENED` تُضاف بصمة SHA-256 لشهادة التوقيع في `<payload>.SIG`، و`Hook.signatureMatches` يقارنها بشهادة
الحزمة وقت التشغيل؛ إعادة توقيع الحزمة تُعطّل الحمولة بدل تنفيذ سلوك معدّل. الاختيار محفوظ في
DataStore ويُقرأ عند كل بناء (`EngineFacade`)، والتدقيق يعرض أي تعارض بين المستوى المعلن والقطع الفعلية.

**حدود معلنة بصراحة:** لا تشفير لملفات dex الأصلية، ولا إخفاء سلوك عن المستخدم، والحماية ترفع كلفة
العبث ولا تمنعها. القائمة نفسها معروضة داخل شاشة الحماية (`PROTECTION_LIMITS_AR`).

## 3.1 التقوية (2.8.1)

| الخطر | قبل | بعد |
|---|---|---|
| ZIP bomb يعلن 2GB ببيانات صغيرة | `ByteArray(declared)` → `OutOfMemoryError` | قراءة متدفقة بسقف 96MB ورفض أي تعارض بين الحجم المعلن والفعلي (`ZIP_CORRUPT` + رسالة عربية) |
| فهرس مركزي يعلن مدخلات غير موجودة | يُقصّ بصمت | رفض صريح: «الفهرس يعلن N مدخلاً لكنه يحوي M فقط» |
| فهرس مركزي أكبر من 2GB | `toInt()` سالب → استثناء غير مصنّف | رفض قبل التخصيص |
| تسريب مفتاح XOR المتكرر | نص جزئي يُستعاد باسم حزمة مشابه | تيار SHA-256 مع nonce لكل بناء |
| ملفات مؤقتة بعد فشل التوقيع | `<out>.apk.unsigned` يبقى | `try/finally` يحذفه دائماً |
| انسحاب صامت إلى المفتاح الافتراضي | لا أثر | `UltimateFacade.keyNote` يظهر بجانب النتيجة |
| تراكم نسخ APK في cache الاستوديو | يبقى كل ملف مختار | يُحذف السابق عند كل اختيار جديد |

## 3.2 عقد المحرك ↔ الحمولة (2.8.2)

المحرك يكتب JSON، والحمولة تقرؤه. لو تغيّر مفتاح في طرف واحد فقط، النتيجة على الجهاز «لا شيء يظهر»
بلا أي خطأ — وهو أسوأ فشل ممكن لأنه يبدو كنجاح. لذلك:

- `ConfigJsonFixture` (اختبارات المحرك) يبني مواصفة كاملة ويُصدّر `PayloadConfig.build(...).toJson()`.
- `ConfigContractTest` يعيش في حزمة `x.h0000000000000000.inj` ليصل إلى أعضاء `Cfg` الحزمة الخاصة،
  ويشغّل **المحلّل الحقيقي** على ذلك النص داخل JVM، ويتحقق من كل حقل يهم العرض.
- `:payload` يُضاف كاعتماد اختبار للمحرك فقط؛ الحمولة تبقى بلا أي اعتماد وقت التشغيل.

قاعدة عملية: أي مفتاح جديد في `PayloadConfig` يحتاج سطراً في المحلّل وسطراً في الاختبار التعاقدي.

## 3.3 اختبار الحزمة الحقيقية (2.8.2)

`RealAppSmokeTest` يشغّل الخط كاملاً على `app/build/outputs/apk/debug/app-debug.apk` — أي على حزمة
أنتجها aapt2/d8 الحقيقيان، لا على fixture صغير. يتحقق من: نجاح المراحل التسع بترتيبها، سلامة التوقيع،
وجود الحمولة في `classesN.dex` جديد، قابلية فك الإعدادات من manifest الناتج، وأن dexاً واحداً فقط
يحمل الفئة المعاد كتابتها مع مرجع `Hook` (بقية ملفات dex تذكرها كمرجع فقط، وهو ما يجعل «أول dex
يحتوي الاسم» فخاً). يُشغَّل تلقائياً إن وُجدت الحزمة، ويتخطى نفسه برسالة عربية واضحة إن لم تُبنَ بعد.

اختبارات التقوية: `ZipHardeningTest` (7 حالات، منها أرشيفات بأحجام معلنة كاذبة)،
`UltimateEnginesCorruptInputTest` (8 حالات مدخلات تالفة لكل محرّك)، و`PipelineProtectionTest`
(6 حالات تشمل بناءً كاملاً موقّعاً وفكّ الإعدادات من داخل الحزمة النهائية).

## 3.4 سلوك الظهور داخل التطبيق (2.8.3)

قواعد الظهور تُنفَّذ في الحمولة (`Store.shouldShow`) لا في المحرك:

| الشرط | المعنى | ما يُحسب |
|---|---|---|
| `EVERY` | كل مرة | لا شيء |
| `FIRST` | أول مرة فقط | عدد مرات العرض = 0 |
| `EVERY_N` | كل N مرة | **عدد المحاولات** (1، N+1، 2N+1…) |
| `PER_VERSION` | مرة لكل إصدار | رقم الإصدار المخزَّن |
| «لا تعرض مجدداً» | يوقف الكل | علم دائم في SharedPreferences |

الفرق بين «العرض» و«المحاولة» جوهري: لو حُسبت العروض، فأي محاولة ممنوعة تُجمّد العدّاد ويصبح
`EVERY_N` مساوياً لـ `FIRST` — وهو خلل حقيقي أُصلح في 2.8.3 وكشفه اختبار سلوكي.

## 3.5 الإجراءات والقفل (2.8.4)

**قاعدة:** لا تعتمد على استثناء ليقع البديل. أي إجراء يفتح شيئاً خارج التطبيق (متجر، شاشة، رابط)
يفحص أولاً بـ`resolveActivity` ثم يقرر، لأن كل مسارات الفتح هنا تلتقط الاستثناء وتعرض رسالة —
فمهما كتبت `try { a } catch { b }` حولها، لن يُنفَّذ `b`.

**سلّم القفل:** الانتظار = `steps[min(attempts-1, steps.size-1)]`. المحاولة التي تبلغ `maxAttempts`
تأخذ آخر درجة في السلّم، ثم يُصفَّر العدّاد. (تصفير العدّاد قبل الحساب يعكس السلّم — وهو ما أُصلح.)

## 3.6 حارس المساحة (2.8.5)

قبل أي نسخ: `needed = size × 3 + 96MB`، ويُقارن بما يعيده `StorageProbe`. ثلاث حالات:
`usable < needed` ← رفض فوري بـ`LOW_STORAGE` مع الرقمين، و`usable == 0` يعني «ممتلئ» لا «غير معروف»
(من لا يستطيع القياس يمرّر `Long.MAX_VALUE`). الرفض يُسجَّل ويحذف مجلد المشروع.

## 3.7 أربع لغات (2.9.0)

| العربية (RTL) | English (LTR) | Русский (LTR) | Türkçe (LTR) |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/lang-ar-home-360dp.png" width="180"> | <img src="docs/screenshots/lang-en-home-360dp.png" width="180"> | <img src="docs/screenshots/lang-ru-home-360dp.png" width="180"> | <img src="docs/screenshots/lang-tr-home-360dp.png" width="180"> |

كيف تُضاف لغة خامسة:

1. `res/values-<tag>/strings.xml` بمفاتيح مطابقة لـ`values/strings.xml` (1042 مفتاحاً + 9 جداول جمع).
2. أضف العنصر إلى `AppLanguage` في `ui/locale/AppLocales.kt` (`tag`, `labelRes`, `language_*`).
3. أضف الوسم إلى `androidResources.localeFilters` في `app/build.gradle.kts`.
4. `./gradlew :app:testDebugUnitTest --tests "*LocalizationResourcesTest"` — يفشل إن نقص مفتاح،
   أو بقي نص عربي في غير العربية، أو اختلفت معاملات التنسيق.

النصوص تُقرأ بـ`stringResource` دائماً؛ ولا يُبنى نص عربي في الكود. الاتجاه يأتي من اللغة نفسها
(لا من إعداد الجهاز): `AppLocales.localizedContext` يتجاوز `resources` و`assets` فقط ويُبقي
`baseContext` الحقيقي، فتعمل `hiltViewModel()` وثيم النشاط كما هي.

| الاستوديو بالعربية | English | Русский | Türkçe |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/lang-ar-studio-360dp.png" width="180"> | <img src="docs/screenshots/lang-en-studio-360dp.png" width="180"> | <img src="docs/screenshots/lang-ru-studio-360dp.png" width="180"> | <img src="docs/screenshots/lang-tr-studio-360dp.png" width="180"> |

### كيف يُترجم نصّ لا يملك مورداً
`:core` و`:engine` لا يملكان موارد، فلا يُكتب فيهما نص للواجهة:

- **مدقّق المواصفة** (`SpecValidator`) يُصدر `SpecIssue(code, detail)`، والواجهة تحلّ الكود إلى
  `R.string.issue_*` في `ui/studio/IssueText.kt`. كود بلا ترجمة يسقط إلى نصّه العربي، فلا يظهر حقل فارغ.
- **فهرس الأخطاء** (`ErrorCatalog`: 38 خطأً + خطأ عام) يُحلّ في `ui/errors/ErrorText.kt` بالكود (`HAP-xxxx`)،
  فتعرض لوحة الخطأ عنواناً وشرحاً وحلاً بلغة الواجهة. `ErrorTextTest` يمنع انحراف الترجمة عن النص العربي
  الأصلي، ويمنع تسرّب العربية إلى `en/ru/tr`.
- **تسميات Enums** (`Confidence`، `ActivityKind`، `EventType`، `InstallLocation`، `Stage`) تُحلّ في
  `ui/locale/EnumLabels.kt` و`StageLabels.kt`؛ الحقل العربي في `:core` يبقى للسجلات فقط.
- **الحمولة (payload)** لا تحتوي نصاً عربياً أصلاً: كل ما تعرضه يأتي من `InjectionSpec`.
- **محتوى الدايلوك الافتراضي** لمشروع جديد يُبنى من موارد اللغة المختارة (`DefaultSpec.create`)،
  فيبدأ المستخدم الإنجليزي بأزرار «OK / Later» لا «حسناً / لاحقاً». أما القوالب الجاهزة فهي
  **محتوى** يختاره المستخدم، فتبقى بلغتها كما كُتبت.

### ما بقي بالعربية ولماذا
- سطور السجل (`logger.info`) وتقرير التشخيص المُصدَّر (`ReportFactory`) فقط. كل ما يراه المستخدم في
  شاشة مترجمة: الأخطاء والتسميات ورسائل التقدّم صارت موارد.

## 3.8 منظومة الحماية (3.1.0)

وحدة `:security` مستقلة تفحص عشر طبقات وتصدر حكماً واحداً (`SECURE` / `GUARDED` / `TAMPERED` /
`BLOCKED`) مع تفسير عربي لكل إشارة:

| الطبقة | ما تكشفه | القرار |
|---|---|---|
| `SIGNATURE` | شهادة التوقيع مقابل بصمة تُحسب من مفتاح التوقيع وقت البناء | عدم تطابق ← شاشة إيقاف، لا «متابعة» |
| `APK_INTEGRITY` | بصمة ملف APK المثبّت + مصدر تحميل الكود | تغيير الملف ← إيقاف |
| `BUILD` | `debuggable`، مفاتيح اختبار النظام | تحذير مرتفع |
| `INSTALLER` | مصدر التثبيت (Play / Appteka / جلسة داخلية / adb) | تحذير عند ادّعاء كاذب |
| `DEBUGGER` | JDWP و`TracerPid` | متوسط/مرتفع |
| `HOOK` | Xposed، LSPosed، Frida، Substrate، patchers | مرتفع |
| `ROOT` | `su`، Magisk، KernelSU، APatch | متوسط |
| `EMULATOR` | بصمات بناء وملفات المحاكي | معلومة |
| `PLAY_INTEGRITY` | رمز Google Play Integrity + حكم الخادم (nonce أحادي الاستخدام) | حسب الخادم |
| `STORAGE` | صلاحية Keystore لتخزين الأسرار | متوسط |

- المصحّح يفحص قبل كل بناء (`BuildService`) أيضاً، فلا يبدأ عمل حساس على عملية مُخترقة.
- الأسرار (مفتاح التثبيت/بصمة APK) تُخزَّن مشفّرة AES-GCM بمفتاح من Android Keystore.
- R8 في نسخة الإصدار: حذف، إخفاء أسماء، `-repackageclasses 'h'`، حذف سجلات `Log`، بلا `keep` شامل.
- واجهة «مركز الأمان» في الإعدادات: الحكم، درجة، كل الطبقات، سجل الأحداث، وتقرير نصي للمشاركة
  لا يحوي أي بيانات شخصية.
- التفاصيل والحدود بصراحة في [`docs/security/threat-model.md`](docs/security/threat-model.md)،
  وعقد خادم التحقق في [`docs/security/integrity-verification.md`](docs/security/integrity-verification.md).

### تشفير النصوص داخل dex (3.1.1)

كل نص في كود التطبيق (`com.haqinpro.*`) يُستبدل وقت البناء باستدعاء فكّ تشفير: `buildSrc` يمرّ على
الـ bytecode بـ ASM ويحوّل `LDC "..."` إلى `StringCipher.d("Base64")`. الفكّ يحدث في الذاكرة فقط،
والقيمة الأصلية لا تظهر في `classes*.dex` — تحقّق منها:

```bash
./tools/verify_hardening.sh    # يفشل إن وجد haqin.db أو haqin_settings أو ro.build.tags في dex
```

- **المفتاح**: مشتق في `build.gradle.kts` الجذر من رقم الإصدار (`haqinStringKeyHex`) ويُحقن في
  الوحدة `:strings`؛ علني بطبيعته لأنه يجب أن يُشحن مع التطبيق، والحماية موجّهة ضد `strings` والقراءة
  اليدوية لا ضد محلّل مصمّم.
- **التغطية**: كل وحدة تُشحن داخل APK تسجّل التحويل بنفسها (`encryptStringLiterals`)، لأن AGP يعزل
  أدوات كل وحدة؛ التحويل في `:app` وحده كان يترك `:core` و`:engine` و`:security` مكشوفة.
- **ما لا يُشفَّر بقصد**: وسائط `invokedynamic` (نصوص دمج السلاسل)، وقيم `const val` (ثابت ترجمة)،
  وأصناف Dagger/Hilt المولّدة لأن R8 يحتاج رؤية أسمائها عبر `-identifiernamestring`.

### خادم التحقق وتثبيت الشهادات

```bash
python3 tools/attestation-server/server.py --self-test          # أربعة عشر سيناريو محلياً
python3 tools/attestation-server/server.py --port 8080 --package com.haqinpro.app \
  --cert-sha256 <sha256-لشهادة التوقيع> --rate-limit 30
```

والتطبيق يثبّت شهادة الخادم عبر `-Phaqin.tlsPins=host=sha256[,sha256]`؛ التفاصيل في
[`tools/attestation-server/README.md`](tools/attestation-server/README.md).

الطلب من خطوتين: التطبيق يطلب nonce من `POST /challenge`، يضعه في رمز Play Integrity، ثم يرسل
الرمز للحكم. الخادم يستهلك كل nonce مرة واحدة (TTL خمس دقائق)، فإعادة إرسال رمز مسروق ترجع
`FAIL`. عنوان التحدي يُشتق من عنوان الحكم تلقائياً، و`--challenge-mode optional` يُبقي السلوك
القديم لمن لا يريد التحدي.

```bash
./gradlew :security:testDebugUnitTest    # 57 اختباراً للطبقات والتشفير والمحرك والحكم
./gradlew :app:assembleRelease           # بناء مقوّى
./tools/verify_hardening.sh              # يتحقق من التوقيع، عدم قابلية التنقيح، غياب أسماء المصدر والأسرار
./tools/security_smoke_test.sh           # على جهاز: تثبيت، تشغيل، ثم حزمة معاد توقيعها يجب أن تُوقف
```

لتشغيل Play Integrity وخادم تحقق حقيقيين:

```bash
./gradlew :app:assembleRelease \
  -Phaqin.playIntegrityProject=123456789012 \
  -Phaqin.attestationUrl=https://attest.example.com/verify \
  -Phaqin.tlsPins=attest.example.com=<sha256-spki> \
  -Phaqin.strictSecurity=true
```

إذا كانت النسخة تُنشر عبر Play App Signing فالشهادة التي يراها التطبيق هي شهادة Google لا شهادة الرفع،
لذا يجب تثبيت بصمة شهادة التوزيع صراحةً وإلا رفض التطبيق نفسه:

```bash
./gradlew :app:assembleRelease -Phaqin.certSha256=<بصمة شهادة التوزيع SHA-256 بالست عشري>
```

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

1. نزّل `HaqinPro-3.2.1-release.apk` وتحقّق من البصمة، ثم ثبّته (قد تحتاج إلى تمكين «تثبيت من مصادر غير معروفة»).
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
| `:security` | طبقات الحماية، الحكم، التخزين المشفّر، تثبيت TLS، Play Integrity |
| `:strings` | فكّ تشفير النصوص وقت التشغيل (`StringCipher`) + مفتاح البناء، بلا أي اعتماد |
| `:app` | واجهة Compose، التنقل، ViewModels، Room، DataStore، WorkManager |

`buildSrc` يحمل أدوات البناء نفسها: `StringEncryptingVisitorFactory` (تحويل ASM لتشفير النصوص) و
`StringCipherCodec` (نفس الخوارزمية، مشتركة مع `:strings`)، و`encryptStringLiterals` التي تستدعيها
كل وحدة.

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

تُشغَّل طبقات الحماية باختبارات JVM صرفة (`:security`، 49 اختباراً) بلا محاكي ولا جهاز،
وتحقق البناء الثقيل (`tools/verify_hardening.sh`) يعمل على ملف APK الناتج في أي CI.
| [`release.yml`](.github/workflows/release.yml) | عند وسم `v*`: يبني، يوقّع، يتحقق، ويصدر Release مع البصمة |

```bash
./gradlew testDebugUnitTest lintDebug qualityCheck    # 390 اختباراً + Lint + بوابة المصادر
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
- **Download:** [`dist/HaqinPro-3.2.1-release.apk`](dist/HaqinPro-3.2.1-release.apk) — sha256 `850ab31a7306ff1f9ef71dded4728383cba05dc94cb00c9edff3e22c376c6c7f`.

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
