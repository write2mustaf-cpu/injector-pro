# خادم حكم Play Integrity · Play Integrity verdict server

التطبيق لا يستطيع الحكم على رمز Play Integrity بنفسه: الرمز مُشفَّر بمفتاح Google ولا يُفكّ إلا
باعتماد حساب خدمة. هذا الخادم هو الطرف الذي يفكّ الرمز ويعيد `PASS` أو `FAIL`، وهو مطابق تماماً
لعقد `AttestationRequest` في `:security`:

```
POST /challenge
{}
→ 200 {"nonce": "<32 hex>", "expires_in": 300}

POST /verify
{"token": "<integrity token>", "nonce": "<من /challenge>", "package": "com.haqinpro.app",
 "version_code": 29, "requested_at": 1712345678901}
→ 200 {"verdict": "PASS" | "FAIL"}
```

كل nonce يُستهلك مرة واحدة (TTL خمس دقائق، مخزن محمي بقفل)، فإعادة إرسال نفس الرمز بنفس nonce
ترجع `{"verdict": "FAIL", "reason": "nonce"}`. التطبيق يطلب nonce قبل طلب الرمز، فيربط Play
Integrity الرمز بهذا الطلب تحديداً. خادم لا يصدر nonce (أو وضع قديم) يعمل بـ
`--challenge-mode optional`، وعندها يقبل الخادم nonce محلياً من التطبيق كما كان سابقاً.

## التشغيل

```bash
cd tools/attestation-server
python3 -m pip install -r requirements.txt
export GOOGLE_APPLICATION_CREDENTIALS=/path/to/service-account.json
python3 server.py --port 8080 --package com.haqinpro.app \
  --cert-sha256 f11bb290efba0c580ae1322399f95cb25f6318290e8d6c65a45e9cec061c5df5 \
  --rate-limit 30
# --challenge-mode optional للوضع القديم، و--rate-limit 0 يوقف الحد
```

ثم ابنِ التطبيق ليستخدمه:

```bash
./gradlew :app:assembleRelease \
  -Phaqin.playIntegrityProject=123456789012 \
  -Phaqin.attestationUrl=https://attest.example.com/verify \
  -Phaqin.tlsPins=attest.example.com=$(openssl s_client -connect attest.example.com:443 </dev/null 2>/dev/null | openssl x509 -pubkey -noout | openssl pkey -pubin -outform der | openssl dgst -sha256 -hex | awk '{print $2}')
```

`-Phaqin.tlsPins` يستعمل صيغة `host=pin[,pin][;host2=pin]`، والبصمة هي SHA-256 لـ
SubjectPublicKeyInfo (تبقى صالحة عند تجديد الشهادة). أي بصمة مشوّهة تُسقَط ولا تُثبَّت.

## ما يقرره الخادم

| الحقل | الشرط |
|---|---|
| `requestDetails.requestPackageName` | يطابق `package` في الطلب (و`--package` إن حُدِّد) |
| `requestDetails.requestHash` | إن وُجد، يجب أن يساوي Base64URL(SHA-256(nonce)) |
| `appIntegrity.certificateSha256Digest` | عند تمرير `--cert-sha256`، يجب أن يحوي بصمة الشهادة الموقِّعة (hex أو base64url) |
| عدد الطلبات | `--rate-limit` لكل عنوان IP في الدقيقة، وبعده `429` مع `Retry-After` |
| `appIntegrity.appRecognitionVerdict` | `PLAY_RECOGNIZED` |
| `deviceIntegrity.deviceRecognitionVerdict` | يحوي `MEETS_DEVICE_INTEGRITY` |

أي حقل ناقص أو متناقض يُنتج `FAIL`. فشل الاتصال بـ Google يعيد `502` مع `verdict: FAIL`، وفشل
الشبكة في التطبيق يعيد `UNKNOWN` ويعرضه التقرير كـ «غير متاح» — لا كنجاح.

## الاختبار بلا شبكة

```bash
python3 server.py --self-test     # أربعة عشر سيناريو محلياً: تحدي، إعادة إرسال، nonce مجهول،
                                  # حزمة أخرى، جهاز ضعيف، شهادة أخرى، حد المعدل، وضع optional
```

وضع `HAQIN_INTEGRITY_STUB=1` مخصّص للاختبار فقط ويطبع تحذيراً على stderr؛ لا تستعمله في الإنتاج.
