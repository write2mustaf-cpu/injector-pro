package com.haqinpro.core.error

data class ErrorInfo(
    val titleAr: String,
    val messageAr: String,
    val solutionAr: String,
    val retryable: Boolean = true,
    /** Internal support code (e.g. `HAP-4001`); empty for errors raised outside the catalog. */
    val code: String = "",
)

object ErrorCatalog {

    /** Resolves a printed code such as `HAP-3001` back to its enum, or null when unknown. */
    fun byCode(code: String): ErrorCode? =
        if (code.isBlank()) null else ErrorCode.entries.firstOrNull { it.code == code }

    fun of(code: ErrorCode, detail: String? = null): ErrorInfo {
        val base = (table[code] ?: DEFAULT).copy(code = code.code)
        return if (detail.isNullOrBlank()) base else base.copy(messageAr = base.messageAr + " (" + detail + ")")
    }

    private val DEFAULT = ErrorInfo(
        "خطأ غير متوقع",
        "حدث خطأ لم نتمكن من تصنيفه.",
        "جرّب مرة أخرى، وإن تكرر أرسل تقرير المشكلة من شاشة السجل."
    )

    private val table: Map<ErrorCode, ErrorInfo> = mapOf(
        ErrorCode.INPUT_UNREADABLE to ErrorInfo(
            "لا يمكن قراءة الملف",
            "تعذر فتح الملف المحدد. قد يكون محذوفاً أو بلا صلاحية قراءة.",
            "أعد اختيار الملف من مدير الملفات، أو انسخه إلى مجلد التنزيلات ثم أعد المحاولة."
        ),
        ErrorCode.INPUT_NOT_APK to ErrorInfo(
            "الملف ليس حزمة أندرويد",
            "الملف المحدد ليس APK/APKS/XAPK صالحاً.",
            "تأكد من اختيار ملف ينتهي بـ .apk أو .apks أو .xapk."
        ),
        ErrorCode.LOW_STORAGE to ErrorInfo(
            "المساحة غير كافية",
            "لا توجد مساحة كافية لإتمام العملية داخل مساحة التطبيق.",
            "أفرغ مساحة من ذاكرة الجهاز ثم أعد المحاولة."
        ),
        ErrorCode.ZIP_CORRUPT to ErrorInfo(
            "الحزمة تالفة",
            "بنية ZIP داخل الحزمة غير سليمة.",
            "أعد تنزيل التطبيق من مصدر سليم ثم أعد المحاولة."
        ),
        ErrorCode.ZIP_ENCRYPTED to ErrorInfo(
            "الحزمة مشفرة",
            "بعض مدخلات الحزمة مشفرة ولا يمكن قراءتها.",
            "لا يمكن تعديل هذه الحزمة. استخدم نسخة غير مشفرة."
        ),
        ErrorCode.ZIP_DUPLICATE_ENTRY to ErrorInfo(
            "مدخلات مكررة",
            "الحزمة تحتوي مدخلات مكررة تمنع البناء الآمن.",
            "سيُعاد بناء الحزمة تلقائياً بإزالة التكرار؛ إن تكرر الخطأ أبلغ عنه."
        ),
        ErrorCode.MANIFEST_MISSING to ErrorInfo(
            "لا يوجد AndroidManifest",
            "الحزمة لا تحتوي AndroidManifest.xml.",
            "تأكد أن الملف حزمة تطبيق كاملة وليس تحديثاً جزئياً."
        ),
        ErrorCode.MANIFEST_UNPARSEABLE to ErrorInfo(
            "تعذر قراءة البيان",
            "صيغة AndroidManifest.xml الثنائية غير مفهومة.",
            "قد يكون التطبيق محمياً أو معدّلاً بأداة أخرى. جرّب نسخة أصلية."
        ),
        ErrorCode.NO_DEX to ErrorInfo(
            "لا توجد ملفات dex",
            "الحزمة لا تحتوي classes.dex.",
            "هذه الحزمة لا تحتوي كوداً قابلاً للحقن."
        ),
        ErrorCode.DEX_PARSE_FAILED to ErrorInfo(
            "تعذر تحليل dex",
            "أحد ملفات dex غير صالح أو محمي.",
            "إن كان التطبيق محمياً بتشفير dex فلا يمكن حقنه. جرّب تطبيقاً آخر."
        ),
        ErrorCode.ACTIVITY_NOT_FOUND to ErrorInfo(
            "لم يتم العثور على الهدف",
            "تعذر العثور على الـ Activity المطلوبة داخل ملفات dex.",
            "أعد التحليل واختر Activity أخرى، أو استخدم وضع «كل الشاشات»."
        ),
        ErrorCode.METHOD_LIMIT to ErrorInfo(
            "حد الدوال ممتلئ",
            "ملف dex الذي يحتوي الشاشة المستهدفة وصل للحد الأقصى (65535 دالة).",
            "اختر شاشة موجودة في dex آخر، أو استخدم وضع التغليف الفرعي."
        ),
        ErrorCode.INJECTION_UNSUPPORTED to ErrorInfo(
            "الحقن غير ممكن هنا",
            "بنية الشاشة المستهدفة لا تسمح بإضافة نقطة الحقن بأمان.",
            "اختر شاشة أخرى من قائمة الشاشات المتاحة، أو استخدم وضع «كل الشاشات»."
        ),
        ErrorCode.PROTECTED_APP to ErrorInfo(
            "التطبيق محمي",
            "تم اكتشاف حماية (تشفير dex أو تحقق توقيع) تمنع التعديل.",
            "لا يمكن ضمان عمل النسخة المعدلة. جرّب على تطبيق آخر أو نسخة غير محمية."
        ),
        ErrorCode.SPLIT_APK to ErrorInfo(
            "حزمة مقسّمة",
            "الملف حزمة مقسّمة إلى أجزاء (base + config)، وتعديل الجزء الأساسي وحده ينتج حزمة لا تُثبَّت فوق الأصل.",
            "وحّد الأجزاء أولاً: bundletool build-apks --mode=universal --bundle=app.aab --output=app.apks ثم اختر ملف app.apks."
        ),
        ErrorCode.ANALYSIS_FAILED to ErrorInfo(
            "تعذر تحليل التطبيق",
            "فشل قراءة بنية الحزمة أو ملفات dex.",
            "تأكد أن الحزمة كاملة وغير محمية، ثم أعد المحاولة."
        ),
        ErrorCode.RESOURCE_PARSE_FAILED to ErrorInfo(
            "تعذر قراءة جدول الموارد",
            "ملف resources.arsc تالف أو بتنسيق غير متوقع، فلا يمكن الوصول إلى الأيقونة أو الموارد.",
            "جرّب فحص الحزمة في «الفحص الجنائي»: إن ظهرت موارد تالفة فالحزمة نفسها معطوبة."
        ),
        ErrorCode.CLONE_FAILED to ErrorInfo(
            "تعذر إنشاء النسخة",
            "فشل إعادة تجميع الحزمة المستنسخة أو توقيعها.",
            "راجع السجل: إن كان السبب توقيعاً فتحقق من المفتاح في الإعدادات، وإن كان مساحةً فأفرغ تخزيناً."
        ),
        ErrorCode.DEX_EDIT_FAILED to ErrorInfo(
            "تعذر تعديل الشيفرة",
            "لم يتمكن المحرك من إعادة بناء ملف dex بعد التعديل، فلم يُكتب أي تغيير.",
            "قلّل عدد الدوال المستهدفة أو اختر dex آخر؛ الملف الأصلي لم يُمس."
        ),
        ErrorCode.RESTORE_FAILED to ErrorInfo(
            "تعذر استعادة النسخة الأصلية",
            "فشل نسخ النسخة الأصلية المحفوظة إلى مجلد المخرجات.",
            "تحقق من المساحة المتاحة، ثم أعد المحاولة. النسخة الأصلية داخل المشروع لم تُمس."
        ),
        ErrorCode.BUILD_FAILED to ErrorInfo(
            "فشل البناء",
            "تعذر إعادة تجميع الحزمة بعد الحقن.",
            "راجع السجل لمعرفة الملف المتسبب، ثم جرّب «إصلاح تلقائي» من شاشة التشخيص."
        ),
        ErrorCode.ALIGN_FAILED to ErrorInfo(
            "فشلت المحاذاة",
            "تعذر محاذاة مدخلات الحزمة على حدود 4KB.",
            "قد يكون الملف كبيراً جداً أو تالفاً؛ جرّب نسخة أخرى من التطبيق."
        ),
        ErrorCode.SIGN_FAILED to ErrorInfo(
            "فشل التوقيع",
            "تعذر توقيع الحزمة بالمفتاح المحدد.",
            "تحقق من كلمة المرور والاسم المستعار، أو استخدم المفتاح الافتراضي من الإعدادات."
        ),
        ErrorCode.KEYSTORE_INVALID to ErrorInfo(
            "المفتاح غير صالح",
            "ملف المفتاح تالف أو بصيغة غير مدعومة.",
            "استورد ملف JKS أو PKCS12 سليماً، أو أنشئ مفتاحاً جديداً."
        ),
        ErrorCode.KEYSTORE_WRONG_PASSWORD to ErrorInfo(
            "كلمة المرور خاطئة",
            "تعذر فتح المفتاح بكلمة المرور المدخلة.",
            "أعد إدخال كلمة المرور الصحيحة."
        ),
        ErrorCode.VERIFY_FAILED to ErrorInfo(
            "فشل التحقق",
            "الحزمة الناتجة لم تجتز فحص التوقيع أو السلامة.",
            "لم يتم تسليم الملف. جرّب إعادة البناء، وإن تكرر أرسل تقرير المشكلة."
        ),
        ErrorCode.INSTALL_SIGNATURE_MISMATCH to ErrorInfo(
            "تعارض توقيع",
            "التطبيق الأصلي مثبت بتوقيع مختلف، ولا يمكن التحديث فوقه.",
            "احذف النسخة الأصلية ثم ثبّت المعدّلة (سيتم فقدان بيانات التطبيق)."
        ),
        ErrorCode.INSTALL_INSUFFICIENT_STORAGE to ErrorInfo(
            "مساحة غير كافية للتثبيت",
            "لا توجد مساحة كافية لتثبيت الحزمة.",
            "أفرغ مساحة ثم أعد المحاولة."
        ),
        ErrorCode.INSTALL_ABI_MISMATCH to ErrorInfo(
            "معمارية غير مدعومة",
            "الحزمة لا تحتوي مكتبات تناسب معالج هذا الجهاز.",
            "استخدم نسخة APK المناسبة لمعمارية جهازك."
        ),
        ErrorCode.INSTALL_SDK_TOO_LOW to ErrorInfo(
            "إصدار أندرويد غير مدعوم",
            "الحزمة تتطلب إصدار أندرويد أحدث من إصدار جهازك.",
            "لا يمكن التثبيت على هذا الجهاز."
        ),
        ErrorCode.INSTALL_CORRUPT to ErrorInfo(
            "الحزمة غير صالحة",
            "رفض النظام الحزمة لأنها تالفة أو غير موقعة بشكل صحيح.",
            "أعد البناء والتوقيع ثم أعد المحاولة."
        ),
        ErrorCode.INSTALL_BLOCKED to ErrorInfo(
            "ممنوع من النظام",
            "منع النظام التثبيت (قد يكون Play Protect أو سياسة الجهاز).",
            "راجع إعدادات Play Protect أو سياسة إدارة الجهاز ثم أعد المحاولة."
        ),
        ErrorCode.INSTALL_UNKNOWN_SOURCES to ErrorInfo(
            "مصادر غير معروفة",
            "التثبيت من هذا التطبيق غير مسموح في إعدادات النظام.",
            "افتح إعدادات «تثبيت التطبيقات غير المعروفة» واسمح لحاقن برو."
        ),
        ErrorCode.INSTALL_USER_CANCELED to ErrorInfo(
            "أُلغي التثبيت",
            "تم إلغاء التثبيت من نافذة النظام.",
            "أعد المحاولة عندما تكون جاهزاً."
        ),
        ErrorCode.INSTALL_UNKNOWN to ErrorInfo(
            "فشل التثبيت",
            "أعاد النظام رمز فشل غير معروف.",
            "راجع السجل، ثم أعد المحاولة أو ثبّت الملف يدوياً من مدير الملفات."
        ),
        ErrorCode.INSTALL_VERSION_DOWNGRADE to ErrorInfo(
            "التطبيق المثبّت أحدث",
            "رقم إصدار الحزمة أقل من الإصدار المثبّت على الجهاز، فيرفض النظام التثبيت.",
            "احذف النسخة المثبّتة ثم ثبّت المعدّل — ستفقد بيانات التطبيق — أو استخدم «الاستنساخ» لتغيير اسم الحزمة ورقم الإصدار."
        ),
        ErrorCode.INSTALL_TARGET_SDK_TOO_LOW to ErrorInfo(
            "إصدار الهدف أقدم من المسموح",
            "أندرويد 14 يمنع تثبيت تطبيق targetSdk أقل من 23.",
            "ارفع targetSdk إلى 23 أو أحدث ثم أعد البناء والتوقيع."
        ),
        ErrorCode.INSTALL_CONFLICT to ErrorInfo(
            "تعارض مع تطبيق مثبّت",
            "صلاحية أو مزوّد محتوى أو مكتبة مشتركة مسجّلة باسم تطبيق آخر.",
            "احذف التطبيق المتعارض أو الأصلي ثم أعد التثبيت."
        ),
        ErrorCode.PAYLOAD_MISSING to ErrorInfo(
            "الحمولة مفقودة",
            "ملف الحمولة المدمج غير موجود داخل التطبيق.",
            "أعد تثبيت حاقن برو من نسخة سليمة."
        ),
        ErrorCode.CONFIG_INVALID to ErrorInfo(
            "إعدادات غير صالحة",
            "إعدادات الحقن غير مكتملة أو غير صحيحة.",
            "أكمل الحقول المطلوبة (العنوان أو الزر) ثم أعد المحاولة."
        ),
        ErrorCode.CANCELLED to ErrorInfo(
            "تم الإلغاء",
            "أُوقفت العملية بناءً على طلبك.",
            "يمكنك الاستئناف من نفس المرحلة دون إعادة العمل.",
            retryable = false
        ),
    )
}
