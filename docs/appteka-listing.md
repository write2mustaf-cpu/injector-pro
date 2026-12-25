# صفحة النشر على Appteka — حاقن برو 3.2.3

## حقائق التطبيق (لا تُغيَّر)
| الحقل | القيمة |
|---|---|
| الحزمة | `com.haqinpro.app` |
| الإصدار | 3.2.3 (versionCode 32) |
| الحجم | 3.4 MB (3,426,779 بايت) |
| minSdk / targetSdk | 24 / 35 |
| التوقيع | APK Signature Scheme v2+v3 (v1 غير مطلوب عند minSdk 24) |
| SHA-256 | `42aff27e6c7b09d6d6c101793821627a353e337d4280484a313cbc1cef320f50` |
| الملف | `dist/HaqinPro-3.2.3-release.apk` |
| شهادة التوقيع (SHA-256) | `f11bb290efba0c580ae1322399f95cb25f6318290e8d6c65a45e9cec061c5df5` — نفس شهادة 3.0.0 و2.9.0، فالتحديث يُثبَّت فوقه |
| صفحة النشر | https://appteka.store/app/861r352879 |

## العنوان
- **عربي:** حاقن برو — استوديو الحقن والتوقيع
- **English:** Haqin Pro — APK Injection Studio

## وصف قصير (سطر واحد)
- **عربي:** أضف دايلوك أو زراً عائماً إلى تطبيق تملكه، ثم أعد بناءه وتوقيعه وتثبيته — كل ذلك على جهازك دون إنترنت.
- **English:** Add a dialog or floating button to an APK you own, then rebuild, sign and install it — entirely offline on your device.

## التصنيف
Tools (id 10) — «أدوات» / «Инструменты».

## الوصف الكامل — عربي
حاقن برو استوديو محلي لتعديل تطبيقات تملكها أو لديك إذن بتعديلها. تختار ملف APK، يفحصه التطبيق
ويخبرك بما فيه، ثم تضيف دايلوك ترحيب أو زراً عائماً، ويعيد بناء الحزمة وتوقيعها وتثبيتها.

ماذا يفعل فعلاً:
• تحليل قبل أي تعديل: الحزمة، الإصدار، min/target SDK، ملفات dex وعدد الدوال، المعماريات، الصلاحيات،
  وكل Activities مع تمييز الـ Launcher.
• كاشف عوائق: حمايات معروفة، حزمة مقسّمة، مساحة غير كافية — تحذير واضح قبل البدء لا فشل صامت.
• حقن دايلوك: عند فتح شاشة محددة أو عند فتح التطبيق أو عند الخروج، وبشروط (كل مرة، أول مرة، كل N مرات،
  مرة لكل إصدار، بعد تأخير). عنوان ونص وألوان وحتى ثلاثة أزرار بإجراءات: رابط، تيليجرام، واتساب، مشاركة،
  تقييم، شاشة محددة، إغلاق.
• حقن زر عائم قابل للسحب يتذكر موضعه، أو عنصر قائمة.
• معاينة حية مطابقة للنتيجة قبل البناء.
• بناء وتوقيع محليان: إعادة تغليف، محاذاة، توقيع v1+v2+v3، ثم فحص الحزمة الناتجة وإثبات وجود الحقن فيها.
• تثبيت مع رسالة مفهومة وحل لكل رمز فشل (تعارض توقيع، مساحة، ABI، SDK…).
• استئناف: إذا فشل التوقيع لا يُعاد البناء من الصفر.
• اختبار سريع: نسخة تجريبية موقّعة تُفحص قبل التسليم النهائي.
• سجل كامل لكل مرحلة قابل للنسخ، وتقرير مشكلة يُصدَّر ملفاً دون أي بيانات شخصية.

الخصوصية: لا إنترنت مطلوب، لا تحليلات، لا تتبع، لا جمع بيانات. كل المعالجة على جهازك، وملفات المشاريع
تُحذف عند انتهاء المهمة أو بطلب منك.

الحدود التي يجب معرفتها: يعمل على تطبيقات تملكها أو لديك إذن بتعديلها. التطبيقات المشفّرة أو التي تتحقق
من توقيعها قد ترفض التعديل، والتطبيق يشرح ذلك مسبقاً بدل أن يفشل بصمت. لا يوفّر أي وسيلة لتجاوز تراخيص
أو حماية.

اللغات: العربية والإنجليزية والروسية والتركية، مع دعم كامل للاتجاه من اليمين إلى اليسار والوضع الداكن.

## الوصف الكامل — English
Haqin Pro is a local studio for modifying APKs you own or are permitted to modify. Pick an APK, let the
app analyse it, add a welcome dialog or a floating button, then rebuild, sign and install the result.

What it actually does:
• Analysis before any change: package, version, min/target SDK, dex files and method counts, ABIs,
  permissions, and every activity with the launcher marked.
• Obstacle detector: known protections, split packages, insufficient space — a clear warning up front
  instead of a silent failure.
• Dialog injection: on a chosen screen, on app start, or on exit; with conditions (every time, first
  time only, every N launches, once per version, after a delay). Title, message, colours, up to three
  buttons with actions: open link, Telegram, WhatsApp, share, rate, specific screen, close.
• Floating button injection: draggable and position-aware, or a menu entry.
• Live preview that matches the real result before you build.
• Local build and signing: repack, align, sign (v1+v2+v3), then verify the produced package and prove
  the injection is inside it.
• Installation with a human explanation and a fix for every failure code.
• Resume: a signing failure does not rebuild everything from scratch.
• Quick test: a signed trial copy, verified before the final package.
• Full per-stage log, and a problem report exported as a file with no personal data.

Privacy: no internet needed, no analytics, no tracking, no data collection. Everything runs on your
device, and project files are removed when the job ends or on request.

Known limits: it works on apps you own or may modify. Encrypted or signature-checking apps may refuse
the change, and the app says so in advance rather than failing silently. It offers no way to bypass
licences or protections.

Languages: Arabic, English, Russian and Turkish, with full RTL and dark mode.

## ترتيب الصور (من ملفات `docs/screenshots/`)
1. `02-home.png` — الواجهة الرئيسية
2. `08-picker.png` — اختيار التطبيق
3. `04-studio.png` — استوديو الحقن
4. `03-dialog-preview.png` — المعاينة الحية
5. `06-projects.png` — المشاريع
6. `05-settings.png` — الإعدادات
7. `07-help.png` — المساعدة
8. `01-consent.png` — شاشة الموافقة الأولى

## ما الجديد في 3.2.3 (whats_new كما نُشر)

```
3.2.3 — Silent install (Shizuku/root) now reads the same failure table as the normal path, so it
stops answering "unknown failure" to an error the other path explains precisely. A stuck su or pm
command no longer freezes the install screen: it is killed at a deadline and reported as a timeout,
and the temporary package in /data/local/tmp is always removed. The GitHub release now publishes the
exact APK the download page serves, so the sha256 you verify is the one we advertise.
```

## ما الجديد في 3.0.1 (الإصدار السابق)

```
3.0.1 — A resumed package is now checked before it is trusted: its size, its archive and its
entry count must match the record, and it is written atomically, so a package cut short by a
crash can never reach signing. The input fingerprint follows the file's content instead of its
length and timestamp, so touching the APK no longer throws a valid resume away.
```

## ما الجديد في 3.0.0 (الإصدار السابق)

```
3.0.0 — A failed signing step no longer redoes the whole job: the aligned package is
reused, so retrying with another key or password resumes in seconds instead of minutes.
«Quick test» now builds a real trial APK and verifies it from disk before the final build
is written; it never ships a weaker check.
```

> ملاحظة عن Appteka: كل بناء يُرفَع يُنشئ صفحة مستقلة بمُعرّف مشتق من بصمة الملف، لكن الموقع
> يربط بناءات الحزمة نفسها تلقائياً في قائمة «versions» بعد نشر أحدثها، والقائمة العامة تُظهر
> الأحدث فقط. الصفحة القديمة 8c3r352796 (2.9.0) تعرض «1 version available · v3.0.0».

## واجهة النشر (REST) — كما جُرّبت فعلياً على 3.0.1

المصادقة: `POST https://appteka.store/api/auth/request` (multipart `email` + ترويسة `X-Device-ID`) يعيد
`request_id`، ثم `POST /api/auth/verify` (multipart `request_id`, `code`) يضبط كوكي `apt_sessid` (HttpOnly).
الرمز 6 أرقام، صالح 5 دقائق، ويمكن استعماله أكثر من مرة خلال صلاحيته.

| الخطوة | الطلب | الحقول |
|---|---|---|
| رفع الحزمة | `POST /api/1/app/upload` | `apk_file` (إلزامي) و`icon_file` (إلزامي، PNG) |
| كتابة بيانات الصفحة | `POST /api/1/app/meta` | `app_id`, `description`, `whats_new`, `category`, `origin`, `source_url` |
| قراءة الحالة | `GET /api/1/app/info?app_id=…` | يعيد `info` + `meta` + `versions` + `capabilities` |

تفاصيل مهمة:
- أسماء الحقول ليست تخمينية: أي اسم آخر يعيد `Error receiving file`، وبلا كوكي يعيد 404/403.
- `POST /api/1/app/meta` **يستبدل** البيانات كلها: أي حقل لا ترسله يُمسح. أرسل الحقول كاملة في كل مرة.
- استعمل `curl --form-string` لا `-F`: علامة `;` داخل النص تجعل `-F` يقطع القيمة عندها.
- `POST /api/1/app/info` للقراءة فقط ويتجاهل الحقول الإضافية؛ `desc_both` غير معروف لدى الخادم.
- `file_status`: `0` منشور، `-2` في المراجعة، `-3` مراجعة بعد تعديل. المراجعة آلية/سريعة، وأي تعديل على
  `meta` يعيد الإدخال إلى المراجعة ثم يعود `0` خلال ثوان.
- رفع لقطات الشاشة: `POST /api/1/screenshot/upload` يقبل **أجزاء متعددة باسم `images`** (لا `screenshots`
  ولا `scr_file`)، كل جزء `image/jpeg` باسم ملف `srcN.jpg`، ويُعيد `{"scr_ids":[...]}`، ثم تُربط بالقائمة عبر
  حقل `scr_ids` المتكرر في `POST /api/1/app/meta` (لأن `meta` يستبدل الحقول كلها). أسماء الحقول صحيحة
  كاعتماد على كود عميل Appteka (‏`com.tomclaw.appsend` 24.0): `qq0.r("images", "src%d.jpg", …)`.
  لقطات 3.0.1 المرفوعة: 8 صور بنفس ترتيب هذا الملف، والتحقق من الترتيب عبر بصمات الملفات في الصفحة.
- أداة النشر: `tools/appteka-publish.sh` تنفّذ الخطوات نفسها (`login`, `upload`, `shots`, `meta`, `status`, `wait`)،
  وتقرأ نص الصفحة من هذا الملف فلا يُعاد كتابته يدوياً.
- صفحة الحزمة الجديدة تصبح عامة فور `file_status = 0` حتى قبل أن تصبح هي «الأحدث» في الصفحة القانونية.

## حالة 3.0.1 على المتجر

| الحقل | القيمة |
|---|---|
| `app_id` | `861r352879` |
| الرابط العام | https://appteka.store/app/861r352879 — «Download حاقن برو APK v3.0.1» |
| حجم الملف المخزَّن | 4,218,566 بايت (مطابق للملف المحلي) |
| SHA-1 للحزمة | `8617563d3d72d52fd7b719d2ee57e7fdeac72701` |
| الوصف / الجديد / التصنيف | محفوظة (الوصف 1850 حرفاً، التصنيف 10 Tools، origin own) |
| الحالة | `file_status = 0` — منشور، و3.0.1 مذكور في قائمة `versions` للصفحة القانونية |
| ملاحظة | الصفحة القانونية `ac8r352814` ما زالت تعرض 3.0.0 كأحدث حتى يرقّيها المتجر |
