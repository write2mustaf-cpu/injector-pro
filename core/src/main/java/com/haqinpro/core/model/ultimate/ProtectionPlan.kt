package com.haqinpro.core.model.ultimate

/**
 * Protection levels are limited to operations this engine really performs. Nothing here claims
 * dex encryption, packers or anti-debugging: those need a custom class loader and are documented
 * as out of scope in README.
 */
enum class ProtectionLevel(val level: Int, val titleAr: String, val operationsAr: List<String>) {
    NONE(0, "بلا حماية إضافية", listOf("لا تغيير: الحمولة تُحقن كما هي.")),

    LIGHT(
        1,
        "أساسي — عزل الحمولة",
        listOf(
            "توليد اسم حزمة فريد للحمولة لكل مشروع (x.<hash>.inj).",
            "إزالة أي تعارض أسماء مع تطبيق الهدف.",
            "تضمين الإعدادات داخل dex بدل ملفات خارجية.",
        ),
    ),

    STANDARD(
        2,
        "متوسط — إخفاء الإعدادات",
        listOf(
            "كل ما في المستوى الأساسي.",
            "تشفير JSON الإعدادات (XOR بمفتاح مشتق) وفكّه وقت التشغيل.",
            "لا تبقى نصوص الدايلوك قابلة للقراءة في dex.",
        ),
    ),

    HARDENED(
        3,
        "متقدم — فحص العبث",
        listOf(
            "كل ما في المستوى المتوسط.",
            "الحمولة تتحقق من بصمة شهادة التوقيع (SHA-256) قبل العمل.",
            "إذا أعاد أحد توقيع الحزمة، لا تعمل الحمولة بدل أن تنفّذ سلوكاً معدّلاً.",
        ),
    );

    companion object {
        fun of(level: Int): ProtectionLevel = entries.firstOrNull { it.level == level } ?: NONE
    }
}

/** Limits stated to the user next to each level; keeps the promise honest. */
val PROTECTION_LIMITS_AR = listOf(
    "لا تشفير لملفات dex الأصلية: التطبيق لا يستطيع تحميل dex مشفّر دون class loader مخصص داخل الهدف.",
    "لا إخفاء لسلوك التطبيق عن المستخدم: كل ما يُحقن مرئي في الاستوديو ويُسجَّل في السجل.",
    "الحماية ترفع كلفة العبث ولا تمنعه نهائياً؛ من يملك الجهاز يمكنه إعادة التوقيع.",
)
