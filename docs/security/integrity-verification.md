# عقد خادم التحقق (Play Integrity) وحماية واجهة التحقق

التطبيق يطلب رمز Play Integrity من Google عندما يُبنى بمشروع سحابي:

```bash
./gradlew :app:assembleRelease \
  -Phaqin.playIntegrityProject=123456789012 \
  -Phaqin.attestationUrl=https://attest.example.com/api/v1/attest
```

بلا هذين الخيارين تُبلّغ الطبقة `PLAY_INTEGRITY_UNAVAILABLE` — ولا تُبلّغ نجاحاً أبداً.
الرمز لا يُحكم عليه داخل التطبيق: لا يمكن التحقق منه إلا بمفاتيح Google Cloud على الخادم.

## 1. مسار الطلب

الطلب من خطوتين: التطبيق يطلب nonce أولاً، يضعه في رمز Play Integrity، ثم يرسل الرمز للحكم.
هكذا يصبح الرمز صالحاً لمرة واحدة عند الخادم ولا يُنفع إعادة إرساله.

```http
POST /challenge HTTP/1.1
Content-Type: application/json

{}
→ 200 {"nonce": "6f1c…", "expires_in": 300}
```

`HttpsAttestationGateway` يشتق عنوان التحدي من عنوان الحكم (`…/verify` ← `…/challenge`)؛ وخادم بلا
هذا المسار (404) يجعل التطبيق يعود إلى nonce محلي، فيبقى السلوك القديم ممكناً عبر
`--challenge-mode optional` على الخادم.

```http
POST /api/v1/attest HTTP/1.1
Content-Type: application/json

{
  "token": "<integrity token>",
  "nonce": "6f1c…",            // من /challenge إن كان الخادم يصدره، وإلا 24 بايت hex محلية
  "package": "com.haqinpro.app",
  "version_code": 27,
  "requested_at": 1770000000000
}
```

الرد المتوقع (يقرأه `HttpsAttestationGateway`):

```json
{ "verdict": "PASS", "reason": "PLAY_RECOGNIZED+MEETS_DEVICE_INTEGRITY" }
```

أي قيمة غير `PASS` تُعامَل `FAIL`، وأي خطأ شبكة أو كود ≠ 200 يُعامَل `UNKNOWN` (لا يُسجَّل نجاح).

## 2. ما يجب أن يفعله الخادم قبل إرجاع PASS

1. `POST https://playintegrity.googleapis.com/v1/com.haqinpro.app:decodeIntegrityToken`
   بحساب خدمة يملك صلاحية، مع `{"integrity_token": "<token>"}`.
2. `requestDetails.packageName == "com.haqinpro.app"`.
3. `appIntegrity.certificateSha256Digest` يحوي بصمة الشهادة الرسمية
   (`f11bb290…` لبناء المفكرة المفتوحة؛ تُستبدل بشهادة المتجر عند النشر). مُنفَّذ عبر
   `--cert-sha256` ويقبل hex أو base64url، ويقارن كل البصمات المعروضة لا أولها فقط.
4. `requestDetails.nonce` يساوي nonce الذي وزّعه الخادم ولم يُستخدم سابقاً (TTL ≤ 5 دقائق،
   تخزين once-only — انظر §3).
5. `requestDetails.timestampMillis` داخل نافذة دقيقتين.
6. `appIntegrity.appRecognitionVerdict == "PLAY_RECOGNIZED"`.
7. `deviceIntegrity.deviceRecognitionVerdict` يحتوي `"MEETS_DEVICE_INTEGRITY"`.
8. اختياري للتوزيع خارج Play: تفعيل `PLAY_RECOGNIZED` لشهادة التوزيع الخاصة بك من Play Console،
   وإلا فسيعود `UNRECOGNIZED_VERSION` للنسخ المثبّتة يدوياً — تعامل معه كـ `UNKNOWN` لا `FAIL`.

## 3. حماية الواجهة نفسها (المطلب 11)

الخادم هو حدّ الثقة، لذا يجب ألا يثق بأي شيء يصل من التطبيق:

| الخطر | الإجراء |
|---|---|
| إعادة إرسال رمز مسروق | nonce يُصدره الخادم من `POST /challenge` ويُستهلك مرة واحدة (TTL 5 دقائق)؛ رمز Play Integrity نفسه صالح ~دقائق فقط. مُنفَّذ في `tools/attestation-server` ومُختبَر: إعادة الإرسال تُعيد `FAIL` |
| طلبات آلية كثيفة | مُنفَّذ لكل IP: `--rate-limit` (افتراضياً 30/دقيقة) بنافذة منزلقة، وبعده `429` مع `Retry-After`. الحد لكل تثبيت يحتاج معرّفاً دائماً، وهو ما يرفضه مبدأ «بلا معرّفات» — لذلك لم يُنفَّذ |
| حكم مُلفَّق من عميل معدّل | الحكم يُحسب على الخادم فقط؛ التطبيق يعرض ما يعيده الخادم |
| انتحال التطبيق | **غير منفَّذ بعد**: يتطلب معرّف تثبيت + مفتاح TOFU + HMAC على جسم الطلب. الخطوة العملية التالية إن قرر المشروع الاحتفاظ بمعرّف تثبيت؛ وحتى ذلك الحين يبقى الحدّ هو تثبيت TLS + شهادة التطبيق + nonce أحادي الاستخدام |
| تسريب الأسرار في APK | لا يوجد أي مفتاح API داخل التطبيق: `tools/verify_hardening.sh` يرفض أي نص يشبه المفتاح |
| MITM | TLS فقط (`network_security_config` يمنع النص الصريح ويستثني شهادات المستخدم)، وتثبيت SPKI عبر `TlsPinning` |

## 3.1 المرجع التنفيذي

- الخادم: [`tools/attestation-server/server.py`](../../tools/attestation-server/server.py) — `POST /challenge`،
  مخزن nonce أحادي الاستخدام، `--challenge-mode required|optional`، و`--self-test` بلا شبكة.
- العميل: [`Attestation.kt`](../../security/src/main/java/com/haqinpro/security/net/Attestation.kt) —
  `challenge()` قبل طلب الرمز، وكل فشل شبكة يعيد `UNKNOWN` لا نجاحاً.
- الاختبارات: `AttestationGatewayTest` يشغّل خادماً محلياً حقيقياً على مقبس، ويتحقق من أن nonce
  الصادر هو نفسه المُرسل في طلب الحكم، وأن 500/JSON تالف/رد غير hex تعطي `UNKNOWN` أو `null`.

## 4. عند غياب الخادم

هذا هو الوضع الافتراضي للمشروع، وهو مقصود: لا شيء يُرسَل، ولا حكم كاذب. الطبقة تعرض
«تم الحصول على الرمز؛ الحكم يحتاج خادماً»، ويبقى الحكم النهائي لطبقات التشغيل المحلية
(الشهادة، سلامة الملف، المصحّح، الحقن).
