# صفحة النشر على Appteka — حاقن برو 3.2.4

## حقائق التطبيق (لا تُغيَّر)
| الحقل | القيمة |
|---|---|
| الحزمة | `com.haqinpro.app` |
| الإصدار | 3.2.4 (versionCode 33) |
| الحجم | 3.4 MB (3,426,780 بايت) |
| minSdk / targetSdk | 24 / 35 |
| التوقيع | APK Signature Scheme v2+v3 (v1 غير مطلوب عند minSdk 24) |
| SHA-256 | `94c965a7fd97f0e9b4df47a1905821def41daaa497096cd15d9333d3fba1af1a` |
| الملف | `dist/HaqinPro-3.2.4-release.apk` |
| شهادة التوقيع (SHA-256) | `f11bb290efba0c580ae1322399f95cb25f6318290e8d6c65a45e9cec061c5df5` — نفس شهادة 3.2.3 و3.0.0 و2.9.0، فالتحديث يُثبَّت فوقه |
| صفحة النشر | https://appteka.store/app/5d5r353392 |

## العنوان
- **عربي:** حاقن برو — استوديو الحقن والتوقيع
- **English:** Haqin Pro — APK Injection Studio

## وصف قصير (سطر واحد)
- **عربي:** أضف دايلوك أو زراً عائماً إلى تطبيق تملكه، ثم أعد بناءه وتوقيعه وتثبيته — كل ذلك على جهازك دون إنترنت.
- **English:** Add a dialog or floating button to an APK you own, then rebuild, sign and install it — entirely offline on your device.

## التصنيف
Tools (id 10) — «أدوات» / «Инструменты».

## الوصف المنشور (عربي + English) — هذا ما يُرسل إلى المتجر

حاقن برو — استوديو محلي لتعديل تطبيقات تملكها: تختار ملف APK، يفحصه التطبيق ويخبرك بما فيه، ثم تضيف
دايلوك ترحيب أو زراً عائماً، ويعيد بناء الحزمة وتوقيعها وتثبيتها. كل شيء على جهازك، دون إنترنت ودون حساب.

ما يميّزه:
• تحليل قبل التعديل: الحزمة، الإصدار، min/target SDK، ملفات dex وعدد الدوال، المعماريات، الصلاحيات،
  وكل الشاشات مع تمييز شاشة البدء.
• كاشف عوائق يشرح الحماية والتقسيم ونقص المساحة قبل البدء، لا بعد الفشل.
• دايلوك قابل للتخصيص: عنوان ونص وألوان وصورة وحتى ثلاثة أزرار بإجراءات (رابط، تيليجرام، واتساب،
  مشاركة، تقييم، شاشة محددة، إغلاق) وبشروط: كل مرة، أول مرة، كل N مرات، مرة لكل إصدار، بعد تأخير.
• زر عائم قابل للسحب يتذكر موضعه.
• معاينة حية مطابقة للنتيجة قبل البناء.
• بناء وتوقيع محليان (v1+v2+v3) ثم فحص الحزمة والتأكد من وجود الحقن فيها.
• تثبيت برسالة عربية مفهومة وحل لكل رمز فشل، وتثبيت صامت اختياري عبر Shizuku أو الجذر.
• استئناف بعد الفشل، ونسخة احتياطية، وتراجع، وتقرير مشكلة يُصدَّر ملفاً دون بيانات شخصية.

كيف تستخدمه:
1. افتح التطبيق واقبل شاشة الموافقة (تعدّل تطبيقات تملكها أو لديك إذن بتعديلها).
2. اختر تطبيقاً مثبتاً أو ملف APK.
3. اقرأ التحليل والعوائق، ثم صمّم الدايلوك أو الزر في الاستوديو مع المعاينة الحية.
4. اضغط «ابنِ» وانتظر المراحل: فك، تحليل، حقن، بناء، محاذاة، توقيع، تحقق.
5. ثبّت النسخة الناتجة؛ وإن ظهر تعارض توقيع فالتطبيق يشرح الحل ويقترح البديل.

الخصوصية: لا إنترنت، لا تحليلات، لا تتبع، لا جمع بيانات؛ ملفات المشاريع تُحذف عند انتهاء المهمة أو بطلبك.
اللغات: العربية والإنجليزية والروسية والتركية، بواجهة RTL كاملة ووضع داكن.
الحدود: يعمل على تطبيقات تملكها أو لديك إذن بتعديلها. التطبيقات المشفّرة أو التي تتحقق من توقيعها قد ترفض
التعديل، والتطبيق يقول ذلك مسبقاً بدل أن يفشل بصمت، ولا يوفّر أي وسيلة لتجاوز تراخيص أو حماية.

---
Haqin Pro is a local studio for modifying APKs you own or are permitted to modify. Pick an APK, let the
app analyse it, add a welcome dialog or a floating button, then rebuild, sign and install the result.

What it actually does:
• Analysis before any change: package, version, min/target SDK, dex files and method counts, ABIs,
  permissions, and every activity with the launcher marked.
• Obstacle detector: known protections, split packages, insufficient space — a clear warning up front
  instead of a silent failure.
• Dialog injection: on a chosen screen, on app start, or on exit; with conditions (every time, first
  time only, every N launches, once per version, after a delay). Full styling: title, text, colours,
  image, up to three buttons with actions (link, Telegram, WhatsApp, share, rate, open a screen, close).
• Draggable floating button that remembers its position, or a menu item.
• Live preview that matches the real result before you build.
• Local build and signing (v1+v2+v3), then the package is verified and the injection is proven present.
• Install with a plain-language reason and a fix for every failure code; optional silent install
  through Shizuku or root.
• Resume after a failure, automatic backup, one-tap undo, and a problem report exported as a file with
  no personal data.

How to use:
1. Open the app and accept the one-time consent screen (you may modify apps you own or are allowed to).
2. Pick an installed app or an APK file.
3. Read the analysis and the warnings, then design the dialog or button in the studio with live preview.
4. Tap Build and follow the stages: unpack, analyse, inject, build, align, sign, verify.
5. Install the result; if the signature clashes, the app explains the fix and offers the alternative.

Privacy: no internet, no analytics, no tracking, no data collection; project files are deleted when the
job ends or on request. Languages: Arabic, English, Russian, Turkish, with full RTL and a dark theme.
Scope: only apps you own or are permitted to modify; protected or signature-checking apps may refuse
the change, and the app says so up front instead of failing silently.

## الوصف الكامل — عربي
حاقن برو استوديو محلي لتعديل تطبيقات تملكها أو لديك إذن بتعديلها. تختار ملف APK، يفحصه التطبيق
ويخبرك بما فيه، ثم تضيف دايلوك ترحيب أو زراً عائماً، ويعيد بناء الحزمة وتوقيعها وتثبيتها.

ماذا يفعل فعلاً:
• تحليل قبل أي تعديل: الحزمة، الإصدار، min/target SDK، ملفات dex وعدد الدوال، المعماريات، الصلاحيات،
  وكل Activities مع تمييز الـ Launcher.
• كاشف عوائق: حمايات معروفة، حزمة مقسّمة، مساحة غير كافية — تحذير واضح قبل البدء لا فشل صامت.
• حقن دايلوك بخمسة شروط: عند فتح الشاشة، عند كل عودة للشاشة، عند فتح التطبيق، عند العودة بعد مغادرة
  التطبيق، وعند الخروج — وبستة تكرارات (كل مرة، أول مرة، كل N مرات، مرة لكل إصدار، مرة كل يوم، مرة كل
  تشغيل، بعد تأخير). عنوان ونص وألوان وحتى ثلاثة أزرار بإجراءات: رابط، تيليجرام، واتساب، مشاركة،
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

## ما الجديد في 3.4.0 (whats_new كما نُشر)

```
3.4.0 — Back handling is correct now. The first back press used to be swallowed even when no dialog
could appear (already shown, "never again", or the screen closing), so the app neither exited nor
showed anything; the interceptor asks first and only then swallows. On Android 13+ apps that deliver
back through OnBackInvokedDispatcher instead of key events, the exit dialog now appears at all — it
registers reflectively, then steps aside after the first use. Also fixed: the "when the app opens"
delay was applied twice (5 seconds became 10), floating buttons and the exit interceptor decorated
screens that were not targeted, and the signature check cost two binder round-trips on every resume
(it now runs once per process). 634 tests, same signing certificate.
```

## ما الجديد في 3.3.0 (الإصدار السابق)

```
3.3.0 — Injection now has five triggers instead of three: add "every time the screen returns" (hooked
after super.onResume, created when the app has none) and "when returning after leaving the app" (real
foreground tracking, so rotating the phone is not mistaken for leaving). Two new schedules: once per
day and once per run. Apps that declare no Application class are no longer rejected: the payload ships
its own and registers it in the manifest. Fixed a silent bug where "the whole app" mode never showed
its dialog with the default trigger. 427 tests, same signing certificate.
```

## ما الجديد في 3.2.4 (الإصدار السابق)

```
3.2.4 — The version badge on the home screen was a fixed string that always said 1.0; it now reads
the real version name from the build, so every release shows its own number instead of a stale one.
Everything else is unchanged: the same signing certificate, the same offline engine, and the same
eight screenshots, regenerated so the store page shows the current version.
```

## ما الجديد في 3.2.3 (الإصدار السابق)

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

## حالة 3.4.0 على المتجر

| الحقل | القيمة |
|---|---|
| `app_id` | `96br353477` |
| الرابط العام | https://appteka.store/app/96br353477 — «Download حاقن برو APK v3.4.0» |
| الحجم | 3,430,981 بايت (نفس ملف `dist/HaqinPro-3.4.0-release.apk`) |
| الوصف | 3834 حرفاً · ما الجديد 765 حرفاً · 8 لقطات |
| صفحة 3.3.0 | https://appteka.store/app/2f6r353452 — تبقى ضمن قائمة `versions` |
| صفحة 3.2.3 | https://appteka.store/app/5d5r353392 |
| حساب النشر | `userbl5hs9@linshi.xyz` (`user_id 605845`) — صندوق قابل للقراءة عبر https://linshi.xyz/userbl5hs9 |
| حجم الملف المخزَّن | 3,429,483 بايت (مطابق لـ `dist/HaqinPro-3.3.0-release.apk`)، `sha1 2f6d9c06…09be` |
| الوصف / الجديد / التصنيف | الوصف 3,834 حرفاً (عربي ثم إنجليزي)، الجديد 582 حرفاً، التصنيف 10 Tools، origin own، 8 لقطات |
| الحالة | `file_status = 0` منشور، ومرتبط في `versions` بعد 3.2.3 |

### ملاحظة: كل رفع ينشئ `app_id` جديداً

`POST /api/1/app/upload` لا يستبدل الملف في الإعلان القديم؛ ينشئ إعلاناً جديداً للحزمة نفسها ثم يربطه
في `versions`. لذلك يجب أن تذهب اللقطات والبيانات إلى **المعرّف الذي أعاده الرفع**، وإلا بقي البناء
الجديد بلا وصف. `tools/appteka-publish.sh` كان يقبل `app_id` قديماً كوسيط ثالث لـ`publish` فيكتب
البيانات على الإعلان السابق — أُزيل الوسيط، وصار `wait` يقرأ `result.info.file_status` للبناء المستهدف
نفسه بدل أن يكتفي بوجود `"file_status":0` لأي إصدار شقيق.

### ملاحظات الحساب (مهمة للمستقبل)
- الحساب الأول أُنشئ على `rareflute29@tempm.email` (صندوق مؤقت ينتهي بعد ساعة، غير قابل للقراءة من خارج
  متصفح من أنشأه)، و`mwings740@gmail.com` مرفوض لأنه مسجَّل لحساب آخر (`409 Email already taken`).
- الحساب الحالي `userbl5hs9@linshi.xyz` قابل للقراءة برمجياً: `GET https://linshi.xyz/api/mails/<short-id>`
  يعيد الرسائل JSON، والدخول إلى Appteka يحتاج رمزاً يُرسل إليه.
- نقل ملكية إعلان غير ممكن: `POST /api/1/app/upload` يعيد نفس `app_id` ويبقى المالك الأول. لنقل الإعلان إلى
  حساب آخر: `POST /api/1/app/delete` (بحساب المالك) ثم رفع جديد بالحساب الآخر، وهذا ما فُعل هنا.
- كل بناء جديد لبصمة مختلفة يُنشئ `app_id` مستقلاً (`d10r353398` لـ 3.2.4) يعيد **308** إلى الصفحة
  القانونية `5d5r353392`، والنسخة تتبدّل في القانونية بعد انتهاء مراجعة البناء. لذلك تُحدَّث القائمة
  (الوصف والجديد واللقطات) على القانونية دائماً، ويُرفع الملف على صفحته الجديدة.
