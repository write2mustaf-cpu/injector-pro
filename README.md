# حاقن برو — Injector Pro

أداة أندرويد محلية (on-device) لحقن دايلوك أو زر عائم داخل تطبيق **تملكه أو لديك إذن صريح بتعديله**، ثم إعادة بناء الحزمة ومحاذاتها وتوقيعها والتحقق منها وتثبيتها — كل ذلك دون إنترنت ودون أي أداة خارجية على الحاسوب.

> **حدود الاستخدام:** التطبيق لا يوفّر أي وسيلة لتجاوز التراخيص أو الحمايات أو إخفاء سلوك عن المستخدم، ولا يجمع بيانات. شاشة موافقة إلزامية تظهر عند أول تشغيل.

---

## 1. البناء

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_SDK_ROOT=/path/to/android-sdk   # platform 35 + build-tools 35.0.0

./gradlew assembleDebug          # حزمة التطبيق
./gradlew :engine:testDebugUnitTest   # اختبارات المحرك (JVM)
```

- `minSdk 24`، `targetSdk 35`، Kotlin 2.x، AGP 8.x.
- كل الأدوات الثقيلة (aapt2، zipalign) **غير مطلوبة على الجهاز**: البناء يتم بتغليف ZIP مباشر + `apksig` + `dexlib2`.
- `:payload` يُترجم إلى dex عند البناء ويُدمج في `:app` كأصل (`assets/payload.dex`).

### المتغيرات الاختيارية للاختبار

| الخاصية | الاستخدام |
|---|---|
| `-PlargeApkPath=/path/app.apk` | يشغّل `LargeApkInjectionTest` على حزمة حقيقية كبيرة |
| `fixtureApkPath` / `payloadDexPath` | تُضبط تلقائياً بواسطة Gradle |

---

## 2. المعمارية

```
:core      نماذج (InjectionSpec, PayloadConfig, AnalysisReport, Stage)، كتالوج الأخطاء، أدوات (JSON/Bytes/IO/تجزئة)
:payload   الحمولة المحقونة: Java خالص بلا AndroidX ولا Kotlin ولا أي اعتمادية خارجية
:engine    فك الحزمة، AXML، dex، البناء، المحاذاة، التوقيع، التحقق، التثبيت، خط المعالجة
:app       واجهة Compose + Hilt + Room + DataStore + ForegroundService
```

### خط المعالجة (Pipeline)

`SELECTED → UNPACKED → ANALYZED → CONFIGURED → INJECTED → BUILT → ALIGNED → SIGNED → VERIFIED`

كل انتقال يُبلَّغ عبر `StageListener` ويُسجَّل في Room. الفشل لا يمس الحالة السابقة، وملفات كل مرحلة تبقى على القرص، فيمكن الاستئناف دون إعادة العمل.

| المرحلة | ما يحدث فعلياً |
|---|---|
| SELECTED | نسخ الحزمة إلى مساحة معزولة داخل التطبيق + فحص المساحة |
| UNPACKED | قراءة مركز دليل ZIP (دعم ZIP64)، رفض المدخلات المشفرة/المكررة |
| ANALYZED | قراءة AXML، تعداد dex وعدد الدوال، ABIs، الصلاحيات، الشاشات، كشف الحمايات |
| CONFIGURED | توليد `PayloadConfig` (JSON عربي مضغوط) وحقنه في `meta-data` بالبيان |
| INJECTED | إنشاء `classesN.dex` للحمولة + تعديل `onCreate` في الأهداف باستدعاء واحد |
| BUILT | إعادة تغليف ZIP مع الحفاظ على الترتيب وأسلوب الضغط (STORED للمكتبات و resources.arsc) |
| ALIGNED | محاذاة كل مدخل غير مضغوط 4 بايت، و`.so` على 4KB/16KB |
| SIGNED | v1 + v2 + v3 عبر `apksig` (v1 تلقائياً عند minSdk < 24) |
| VERIFIED | `ApkVerifier` + فحص CRC لكل مدخل + `getPackageArchiveInfo` |

---

## 3. آلية الحقن

### الحمولة

- حزمة فريدة لكل مشروع: `x.h<16 hex>.inj` (مشتقة من hash المشروع).
- 9 أصناف Java: `Hook`, `Cfg`, `Json`, `Store`, `Ui`, `DialogController`, `FabController`, `Actions`, `BackInterceptor`.
- تعتمد على `android.app.AlertDialog` و`View` مبنية برمجياً → تعمل مع أي تطبيق (Material أو لا).
- كل استدعاء داخل `Hook.run` محاط بـ `try/catch (Throwable)`؛ فشل الدايلوك لا يُسقط التطبيق.
- التحقق من `isFinishing`/`isDestroyed` قبل كل عرض، والعرض على `runOnUiThread`.

### نقطة الحقن

```smali
invoke-super {v0, v1}, L<super>;.onCreate(Landroid/os/Bundle;)V
invoke-static {v0}, Lx/h<hash>/inj/Hook;->run(Landroid/app/Activity;)V
```

- `DexInjector` يحلّ الوراثة فعلياً (لا يعتمد على الأسماء) ويعيد كتابة `methods`/`directMethods`/`virtualMethods` بشكل متسق.
- إن غابت `onCreate` تُنشأ بالـ prototype الصحيح مع استدعاء `super` للأب الحقيقي.
- الحمولة دائماً في dex مستقل (`classesN.dex`) فلا نلمس dex الأصلي إلا بسطر الحقن، ولا مشكلة 65536.

### الإعدادات

تُمرَّر كـ JSON واحد داخل `<meta-data android:name="x.h<hash>.inj.CONFIG" android:value="{...}"/>` — لا ملفات خارجية ولا صلاحيات إضافية في التطبيق الهدف.

---

## 4. إضافة نوع حقن جديد

1. أضف الحقل إلى `InjectionSpec` في `:core` (مع `@Serializable` وقيمة افتراضية) وإلى `PayloadConfig` إن احتاج تمريراً.
2. ترجمه في `PayloadConfig.build(...)` (اختصارات مفاتيح JSON).
3. استهلكه في الحمولة: أضف صنفاً في `:payload` (Java فقط) واستدعه من `Hook.run` داخل `try/catch`.
4. أضف واجهة التحرير في `StudioScreen` + معاينة في `DialogPreview`.
5. أضف اختباراً في `:engine` يتحقق من ظهور المفتاح في meta-data ومن الحقن في dex.

---

## 5. الموثوقية

- **بناء**: تغليف مباشر بلا aapt2 (المسار الافتراضي)، مع إعادة بناء تلقائية عند اكتشاف مدخل غير محاذ أو توقيع قديم.
- **توقيع**: `zipalign` منطقي (حشو حقل extra) قبل التوقيع، ثم تحقق داخلي بـ `apksig` **و** فحص CRC لكل مدخل.
- **تثبيت**: `PackageInstaller` مع خريطة كاملة لرموز الفشل (`STATUS_*`) إلى رسائل عربية + حل، وفتح إعداد «المصادر غير المعروفة» عند الحاجة.
- **تراجع**: نسخة الحزمة الأصلية تبقى في مجلد المشروع، وزر الحذف يزيل كل المخرجات.
- **سجل**: كل مرحلة تُسجّل (وقت، مستوى، رسالة) ويُمكن تصديرها/مشاركتها كتقرير نصي.

---

## 6. الاختبارات

`./gradlew :engine:testDebugUnitTest` يشغّل:

| الاختبار | ما يثبته |
|---|---|
| `DexInjectionUnitTest` | إنشاء `onCreate`، تجنب الحقن المزدوج، صحة عدد السجلات |
| `AxmlRoundTripTest` | قراءة/كتابة AXML متطابقة، إضافة `meta-data` بمعرّف مورد صحيح |
| `PipelineEndToEndTest` | الخط كاملاً على حزمة اختبارية + توقيع + تحقق |
| `LargeApkInjectionTest` | حزمة حقيقية 23MB و26 dex: يضيف `classes27.dex` ويحقن في Activity مولّدة بـ Hilt |

`./gradlew :app:testDebugUnitTest` يشغّل اختبارات Robolectric التي تُصيّر الشاشات الرئيسية والمعاينة الحية للتأكد من عدم وجود انهيار في التركيب (composition).

### تحقق خارجي فعلي (مخرجات حقيقية)

| الحزمة | الحجم | dex | النتيجة |
|---|---|---|---|
| `musaidi` (chat debug) | 68MB | 3 + 12 مكتبة أصلية | `classes4.dex` أُضيف، الحقن في `com.musaidi.app.MainActivity.onCreate` بعد `super`، `apksigner verify` → v2+v3 ✔ |
| `injector-pro` (debug) | 23MB | 26 | `classes27.dex` أُضيف، الحقن في `MainActivity` (Hilt) ✔ |

مقتطف من dex الناتج لتطبيق Musaidi (لاحظ `invoke-static/range` لأن السجل > 15):

```smali
invoke-super/range {v29, v30}, Lcom/musaidi/app/Hilt_MainActivity;.onCreate:(Landroid/os/Bundle;)V
invoke-static/range {v29}, Lx/h3dc1a0f2054deef5/inj/Hook;.run(Landroid/app/Activity;)V
```

تحقق خارجي مستخدم أثناء التطوير: `apksigner verify` و`aapt2 dump xmltree` و`dexdump` على المخرجات.

> ملاحظة بيئة: مشروع Musaidi يتطلب JDK 21 لبناء نسخته (اعتمادية `litertlm`)، بينما حاقن برو نفسه يُبنى على JDK 17.

---

## 7. الافتراضات والقرارات

1. **لا aapt2 على الجهاز**: أسرع وأكثر موثوقية، ولا حاجة لإعادة ترجمة الموارد.
2. **الحمولة في dex مستقل دائماً**: يبسّط التعديل ويمنع مشاكل method limit.
3. **AXML يُعاد بناؤه بالكامل**: تجنّب تعديلات موضعية هشّة؛ يُحتفظ بترتيب العقد وقيم السمات ومعرّفات الموارد.
4. **التوقيع بمفتاح افتراضي** إن لم يحدد المستخدم مفتاحاً (يُنشأ مرة واحدة ويُخزَّن مشفّراً).
5. **اللغة الافتراضية عربية** مع دعم إنجليزي كامل وRTL.
6. **الحقن في Application** يعتمد على `onCreate` الخاص به أو إنشائه إن غاب.

---

## 8. الخصوصية

لا إنترنت، لا تحليلات، لا معرّفات، لا إرسال تلقائي لأي شيء. الحزم والملفات تبقى داخل مساحة التطبيق الخاصة وتُحذف مع المشروع.
