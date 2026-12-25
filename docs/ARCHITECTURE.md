# المعمارية · Architecture

## نظرة عامة

```text
┌──────────────────────────── :app ────────────────────────────┐
│ Compose UI · ViewModels · Navigation · Room · DataStore      │
│ EngineFacade (تنسيق) · BuildService (Foreground) · Installer │
└───────────────┬──────────────────────────────┬───────────────┘
                │                              │
        ┌───────▼──────── :engine ───────┐  ┌──▼──── :payload ───┐
        │ ApkAnalyzer  DexInjector       │  │ Java خالص          │
        │ ApkBuilder   ZipWriter         │  │ Cfg/Events/Dialog  │
        │ ApkSigner    ApkVerifier       │  │ Lock/Fab/Page      │
        │ ApkInstaller InjectionScanner  │  │ Logs               │
        └───────┬────────────────────────┘  └──┬─────────────────┘
                │                              │
        ┌───────▼──────── :core ───────────────▼─────────────────┐
        │ النماذج · ErrorCode/EngineException · IoUtils          │
        │ PasswordHash · StorageProbe · JsonCodec · Formatters   │
        └────────────────────────────────────────────────────────┘
```

## خط المعالجة

| المرحلة | ما يحدث | أين |
|---|---|---|
| `SELECTED` | نسخ المدخل إلى مساحة عمل معزولة والتحقق من المساحة المتاحة | `Pipeline` |
| `UNPACKED` | قراءة ZIP بالتدفق، فك الـ manifest الثنائي (AXML)، استخراج dex/libs | `ApkAnalyzer` |
| `ANALYZED` | الحزمة، الإصدار، SDK، الـ dex والـ methods، ABIs، الصلاحيات، Activities، العوائق | `ApkAnalyzer` |
| `CONFIGURED` | تحويل `InjectionSpec` إلى JSON نهائي مع تعمية القفل | `PayloadBuilder` |
| `INJECTED` | إزالة أي حمولة سابقة، توليد dex مستقل، وإضافة سطر الحقن | `DexInjector`, `InjectionScanner` |
| `BUILT` | تغليف ZIP مع الحفاظ على ترتيب الإدخالات وأسلوب الضغط | `ApkBuilder` |
| `ALIGNED` | محاذاة 4KB (و16KB للمكتبات الحديثة) | `ApkBuilder` |
| `SIGNED` | v1 + v2 + v3 بحسب minSdk | `ApkSigner` |
| `VERIFIED` | `apksigner`-equivalent عبر apksig + فحص ZIP + `getPackageArchiveInfo` | `ApkVerifier` |
| `INSTALLED` | جلسة `PackageInstaller` مع تصنيف كل رمز فشل | `ApkInstaller` |

كل انتقال يُسجَّل في Room مع الوقت والرسالة والتفاصيل. إذا فشل انتقال، تبقى الحالة السابقة صالحة ويُعاد الاستئناف من آخر مرحلة ناجحة.

## الحقن: لماذا dex مستقل؟

1. **صفر تعارض:** الحمولة لا تعتمد على Kotlin ولا AndroidX ولا أي مكتبة؛ تُترجم إلى dex مستقل (`classesN.dex`) فتُحمَّل كجزء من التطبيق دون أن تلمس dex الأصلي.
2. **تعديل أدنى:** التغيير الوحيد في dex الأصلي هو سطر واحد بعد `super.onCreate`:

```smali
invoke-static {p0}, Lx/h0123456789abcdef/inj/Hook;->run(Landroid/app/Activity;)V
```

3. **`.locals` آمنة:** الاستدعاء يستخدم `p0` فقط، فلا حاجة إلى زيادة عدد الـ registers في الغالب؛ وعند الحاجة تُحسب تلقائياً.
4. **تحليل وراثة لا أسماء:** البحث عن `onCreate` يتم عبر شجرة الوراثة، لذا يعمل مع الكود المموّه.
5. **`onCreate` مفقودة:** تُنشأ تلقائياً مع استدعاء `super` الصحيح بحسب الأب الفعلي.

### أربع نقاط حقن، لا نقطة واحدة

| الشرط | نقطة الحقن | الاستدعاء |
| --- | --- | --- |
| عند فتح الشاشة | بعد `super.onCreate` | `Hook->run(Landroid/app/Activity;)V` |
| عند كل عودة للشاشة | بعد `super.onResume` (تُنشأ إن غابت) | `Hook->runResume(Landroid/app/Activity;)V` |
| عند فتح التطبيق | `Application.onCreate` | `Hook->runApp(Landroid/app/Application;)V` |
| عند العودة بعد مغادرة التطبيق | `Application.onCreate` + `registerActivityLifecycleCallbacks` | `Hook->runApp(...)` |
| عند الخروج | `Activity.attachBaseContext` + اعتراض الرجوع | `Hook->attachBase(Landroid/app/Activity;)V` |

إذا لم يعرّف التطبيق `Application` خاصة، تُسجَّل `x.h<token>.inj.App` (من الحمولة) عبر `android:name`
في المانيفست، فتعمل شروط مستوى التطبيق على أي حزمة. و`App` ينادي `super.onCreate()` أولاً ثم الحمولة
داخل `try/catch`، فلا يضيف سلوكاً للتطبيق المضيف.

**الرجوع على أندرويد 13+:** التطبيقات الحديثة تُسلّم الرجوع عبر `OnBackInvokedDispatcher` بلا
`KeyEvent`، فيسجّل المعترض `OnBackInvokedCallback` بالتأمل (بأولوية `PRIORITY_OVERLAY`)، ويُلغي تسجيله
بعد أول استخدام ثم ينادي `onBackPressed()` حتى لا يحجب زر الرجوع عن التطبيق المضيف. ولا يبتلع المعترض
الرجوع إلا إذا كان `DialogController.canShow` صحيحاً، فالسؤال لا يحرق فرصة عرض ولا يترك ضغطة بلا أثر.

**تمييز العودة عن تدوير الشاشة:** عدّاد الشاشات النشطة يُنقص في `onActivityStopped`، ولا يُعتبر الصفر
مغادرةً للتطبيق إذا كان `isChangingConfigurations()` صحيحاً — وإلا ظهر «اشتقنا لك» عند كل دوران.

### منع الحقن المزدوج

`InjectionScanner` يبحث عن واصفات بالصيغة `Lx/h<16 hex>/inj/` وعن مالك الخطاف المنتهي بـ `/Hook;`. عند إعادة الحقن تُزال الحمولة القديمة أولاً، فلا تتراكم النسخ ولا تتعارض الإعدادات.

### الموثوقية في وقت التشغيل

- `runOnUiThread` لكل تفاعل واجهة.
- التحقق من `isFinishing` و`isDestroyed` قبل أي عرض.
- كل نقطة دخول تلتقط `Throwable` وتُسجّلها عبر `Logs.swallow` — فشل الدايلوك لا يُسقط التطبيق.

## البناء بلا aapt2

الهدف: أقل عدد من نقاط الفشل. لا تُعاد ترجمة الموارد؛ يُعدَّل `AndroidManifest.xml` الثنائي عند الحاجة، ويُعاد التغليف مع الحفاظ على:

- ترتيب إدخالات ZIP الأصلي.
- أسلوب الضغط لكل ملف (`STORED` للمكتبات الأصلية و`resources.arsc`).
- `extractNativeLibs` ومحاذاة المكتبات.
- إزالة الإدخالات المكررة والمسارات غير القياسية قبل الكتابة.

## الأمان

| العنصر | التنفيذ |
|---|---|
| كلمة سر القفل | PBKDF2WithHmacSHA1، 120,000 دورة، ملح 16 بايت، مقارنة بزمن ثابت، توأم Java في الحمولة |
| مفاتيح التوقيع | Android Keystore أو ملف مشفّر؛ تصدير/استيراد JKS/PKCS12 بطلب المستخدم |
| الشبكة | لا اتصال شبكي في مسار المعالجة؛ لا تحليلات ولا تتبع |
| ملفات المشاريع | داخل مساحة التطبيق الخاصة، تُحذف بعد المهمة أو بطلب المستخدم |

## إضافة نوع حقن جديد

1. أضف النموذج في `core/.../model/InjectionSpec.kt`.
2. أضف حقل JSON في `payload/.../inj/Cfg.java` وقراءته في `Cfg.parse`.
3. نفّذ السلوك في `payload/.../inj/` داخل `Events` أو كنقطة دخول جديدة، مع الالتزام بقاعدة «لا انهيار».
4. اربط النقطة في `Hook.run` أو `Hook.install` بحسب التوقيت المطلوب.
5. أضف عنصر التحكم في `app/.../ui/screens/StudioScreen.kt` والمعاينة في `DialogPreview`.
6. أضف اختباراً في `engine/src/test/.../StudioV2InjectionTest.kt` يتحقق من وجود الواصف داخل dex الناتج، واختباراً في `app/src/test` للمعاينة.

## قرارات معمارية مسجّلة

| القرار | السبب |
|---|---|
| dex مستقل للحمولة دائماً | يمنع تجاوز حد 65536 method ويُبقي dex الأصلي شبه سليم |
| تغليف ZIP مباشر قبل aapt2 | أقل عرضة للفشل، ولا يحتاج أدوات خارجية على الجهاز |
| `StorageProbe` كواجهة | يسمح باستخدام `StorageManager` على أندرويد وجافا خالص في الاختبارات |
| `:payload` بلا Kotlin | يمنع أي تعارض مع تطبيق الهدف |
| فحص Lint مع `warningsAsErrors` | لا يُسمح بتحذير جديد يدخل المستودع |
