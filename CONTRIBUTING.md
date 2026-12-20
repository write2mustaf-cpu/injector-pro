# المساهمة · Contributing

شكراً لاهتمامك. المشروع يخصّ **تعديل تطبيقات يملكها المستخدم أو لديه إذن بتعديلها**؛ لا تُقبل أي مساهمة تسهّل تجاوز التراخيص أو الحمايات أو إخفاء سلوك عن المستخدم أو جمع بيانات.

## قبل أن تبدأ

1. ابحث في الـ Issues المفتوحة والمغلقة عن عمل مشابه.
2. للميزات الكبيرة: افتح [اقتراح ميزة](.github/ISSUE_TEMPLATE/feature_request.yml) أولاً وناقش النطاق.
3. للثغرات: [`SECURITY.md`](SECURITY.md) فقط.

## بيئة التطوير

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_SDK_ROOT=/path/to/android-sdk   # platform 35 + build-tools 35.0.0
./gradlew assembleDebug test lintDebug
```

## معايير القبول لكل Pull Request

- [ ] `./gradlew assembleDebug` ينجح.
- [ ] `./gradlew test` ينجح، وأُضيف اختبار لكل سلوك جديد.
- [ ] `./gradlew lintDebug` بلا أخطاء وبلا تحذيرات (التحذيرات تُعامل كأخطاء).
- [ ] `./gradlew qualityCheck` ينجح (لا TODO/FIXME، لا دوال فارغة، لا `printStackTrace`).
- [ ] لا انهيار، لا فشل صامت: كل خطأ جديد له `ErrorCode` ورسالة عربية وحل مقترح.
- [ ] الواجهة تدعم RTL والعربية والإنجليزية وتكبر الخط وTalkBack.
- [ ] لا اعتماديات جديدة في `:payload` (يجب أن يبقى Java خالصاً بلا AndroidX).
- [ ] لا أسرار ولا مفاتيح ولا مسارات شخصية في الكود أو السجلات.

## أسلوب الكود

| القاعدة | التفصيل |
|---|---|
| اللغة | Kotlin، Compose، Material 3، بلا WebView |
| التعليقات | تشرح «لماذا» فقط؛ لا تكرر الكود ولا تروي تاريخ التغييرات |
| الأسماء | إنجليزية للكود، عربية للواجهة عبر موارد النصوص |
| الأخطاء | `EngineException` مع `ErrorCode` + رسالة بشرية + `suggestion` |
| الملفات | ملف واحد لكل مسؤولية؛ لا نسخ بأسماء مختلفة |
| الالتزامات | `type(scope): summary` — مثال: `feat(engine): retry signing with default key` |

## مراجعة الكود

كل PR يحتاج:
1. بناء واختبارات خضراء في CI.
2. مراجعة واحدة على الأقل.
3. توافق مع معايير القبول أعلاه.

## English

Contributions must keep the tool limited to apps the user owns or is authorised to modify. Run `./gradlew assembleDebug test lintDebug qualityCheck` before opening a PR, add tests for new behaviour, and keep `:payload` free of Kotlin/AndroidX dependencies.
