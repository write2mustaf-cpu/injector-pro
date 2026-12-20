package com.haqinpro.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One step of a button action chain. */
@Serializable
enum class EventType {
    @SerialName("CLOSE") CLOSE,
    @SerialName("URL") URL,
    @SerialName("PACKAGE") PACKAGE,
    @SerialName("CALL") CALL,
    @SerialName("COPY") COPY,
    @SerialName("SHARE") SHARE,
    @SerialName("RATE") RATE,
    @SerialName("ACTIVITY") ACTIVITY,
    @SerialName("BROADCAST") BROADCAST,
    @SerialName("DELAY") DELAY,
    @SerialName("SAVE") SAVE,
    @SerialName("DIALOG") DIALOG,
    @SerialName("CONDITION") CONDITION,
    @SerialName("TOAST") TOAST,
    @SerialName("EXIT") EXIT,
    @SerialName("SNOOZE") SNOOZE,
    ;

    val labelAr: String
        get() = when (this) {
            CLOSE -> "إغلاق الدايلوك"
            URL -> "فتح رابط"
            PACKAGE -> "فتح تطبيق بحزمة"
            CALL -> "اتصال برقم"
            COPY -> "نسخ نص"
            SHARE -> "مشاركة"
            RATE -> "تقييم التطبيق"
            ACTIVITY -> "فتح شاشة داخلية"
            BROADCAST -> "إرسال Broadcast"
            DELAY -> "تأخير زمني"
            SAVE -> "حفظ قيمة"
            DIALOG -> "إطلاق دايلوك آخر"
            CONDITION -> "تنفيذ شرطي"
            TOAST -> "رسالة قصيرة"
            EXIT -> "إغلاق التطبيق"
            SNOOZE -> "تأجيل الدايلوك"
        }

    val hintAr: String
        get() = when (this) {
            CLOSE -> ""
            URL -> "الرابط الكامل https://…"
            PACKAGE -> "اسم الحزمة مثل com.telegram.messenger"
            CALL -> "رقم الهاتف"
            COPY -> "النص المنسوخ"
            SHARE -> "النص المشارك (اتركه فارغاً لنص الدايلوك)"
            RATE -> ""
            ACTIVITY -> "اسم الكلاس الكامل داخل التطبيق الهدف"
            BROADCAST -> "الأكشن المخصص مثل com.app.EVENT"
            DELAY -> "المدة بالملي ثانية"
            SAVE -> "مفتاح الحفظ"
            DIALOG -> "رقم الدايلوك (0 = الأساسي)"
            CONDITION -> "المفتاح المطلوب في SharedPreferences"
            TOAST -> "نص الرسالة"
            EXIT -> ""
            SNOOZE -> "مدة التأجيل بالثواني"
        }

    /** Second text field shown in the editor, if the event needs one. */
    val secondHintAr: String?
        get() = when (this) {
            SAVE -> "القيمة المحفوظة"
            SNOOZE -> "أقصى عدد مرات تأجيل (0 = بلا حد)"
            PACKAGE -> "رسالة بديلة عند عدم التثبيت"
            else -> null
        }
}

/**
 * A single action in a chain. [then]/[otherwise] are only used by [EventType.CONDITION],
 * which keeps the model recursive and lets the payload evaluate nested branches.
 */
@Serializable
data class EventSpec(
    @SerialName("t") val type: EventType = EventType.CLOSE,
    @SerialName("v") val value: String = "",
    @SerialName("v2") val value2: String = "",
    @SerialName("k") val key: String = "",
    @SerialName("th") val then: List<EventSpec> = emptyList(),
    @SerialName("el") val otherwise: List<EventSpec> = emptyList(),
) {
    fun summaryAr(): String {
        val detail = when (type) {
            EventType.CLOSE, EventType.RATE, EventType.EXIT -> ""
            EventType.SAVE -> "$key = $value"
            EventType.CONDITION -> "إن وُجد «$key» → ${then.size} حدث / وإلا ${otherwise.size}"
            EventType.DIALOG -> "دايلوك #$value"
            EventType.DELAY -> "$value مللي ثانية"
            EventType.SNOOZE -> "$value ثانية"
            else -> value.ifBlank { value2 }
        }
        return if (detail.isBlank()) type.labelAr else "${type.labelAr}: $detail"
    }
}

/** Maps a legacy single action to the equivalent chain so old specs keep working. */
fun legacyEvents(action: ButtonAction, value: String): List<EventSpec> = when (action) {
    ButtonAction.DISMISS -> listOf(EventSpec(EventType.CLOSE))
    ButtonAction.URL -> listOf(EventSpec(EventType.URL, value))
    ButtonAction.TELEGRAM -> listOf(EventSpec(EventType.URL, "https://t.me/${value.trimStart('@', '/')}"))
    ButtonAction.WHATSAPP -> listOf(EventSpec(EventType.URL, "https://wa.me/${value.filter { it.isDigit() }}"))
    ButtonAction.SHARE -> listOf(EventSpec(EventType.SHARE, value))
    ButtonAction.RATE -> listOf(EventSpec(EventType.RATE))
    ButtonAction.ACTIVITY -> listOf(EventSpec(EventType.ACTIVITY, value))
    ButtonAction.EXIT -> listOf(EventSpec(EventType.EXIT))
}
