package com.haqinpro.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * File format of a settings backup. Only choices the user made are stored: the signing key path,
 * consent and anything device-specific stay out so a backup can move between devices safely.
 */
@Serializable
data class SettingsBackup(
    val version: Int = CURRENT_VERSION,
    val theme: String? = null,
    val language: String? = null,
    val keepWorkspace: Boolean? = null,
    val pageAlignment16k: Boolean? = null,
    val quickTest: Boolean? = null,
    val autoBackup: Boolean? = null,
    val verifyCrc: Boolean? = null,
    val silentInstall: Boolean? = null,
    val signV1: Boolean? = null,
    val signV2: Boolean? = null,
    val signV3: Boolean? = null,
    @SerialName("keyAlias") val keyAlias: String? = null,
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

sealed interface SettingsRestore {
    data class Applied(val settings: SettingsBackup, val fieldCount: Int) : SettingsRestore
    data class Invalid(val reasonAr: String) : SettingsRestore
}

object SettingsBackupCodec {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun encode(settings: AppSettings): String = json.encodeToString(
        SettingsBackup.serializer(),
        SettingsBackup(
            theme = settings.theme.name,
            language = settings.language,
            keepWorkspace = settings.keepWorkspace,
            pageAlignment16k = settings.pageAlignment16k,
            quickTest = settings.quickTest,
            autoBackup = settings.autoBackup,
            verifyCrc = settings.verifyCrc,
            silentInstall = settings.silentInstall,
            signV1 = settings.signV1,
            signV2 = settings.signV2,
            signV3 = settings.signV3,
            keyAlias = settings.defaultKeyAlias,
        ),
    )

    /** Parses a backup and rejects it with a readable reason instead of applying half a file. */
    fun decode(raw: String): SettingsRestore {
        if (raw.isBlank()) return SettingsRestore.Invalid("الملف فارغ.")
        val parsed = runCatching { json.decodeFromString(SettingsBackup.serializer(), raw) }
            .getOrElse { return SettingsRestore.Invalid("الملف ليس نسخة إعدادات صالحة (JSON غير متوقّع).") }
        if (parsed.version > SettingsBackup.CURRENT_VERSION) {
            return SettingsRestore.Invalid(
                "النسخة الاحتياطية من إصدار أحدث (${parsed.version}). حدّث التطبيق ثم أعد الاستيراد.",
            )
        }
        if (parsed.theme != null && runCatching { ThemeMode.valueOf(parsed.theme) }.isFailure) {
            return SettingsRestore.Invalid("قيمة المظهر «${parsed.theme}» غير معروفة.")
        }
        if (parsed.language != null && parsed.language !in SUPPORTED_LANGUAGES) {
            return SettingsRestore.Invalid("اللغة «${parsed.language}» غير مدعومة.")
        }
        if (parsed.signV1 == false && parsed.signV2 == false && parsed.signV3 == false) {
            return SettingsRestore.Invalid("الملف يوقف كل مخططات التوقيع — لن تُثبَّت الحزمة.")
        }
        val fields = parsed.fieldCount()
        if (fields == 0) return SettingsRestore.Invalid("الملف لا يحوي أي إعداد قابل للتطبيق.")
        return SettingsRestore.Applied(parsed, fields)
    }

    private val SUPPORTED_LANGUAGES = setOf("ar", "en")

    private fun SettingsBackup.fieldCount(): Int = listOfNotNull(
        theme, language, keepWorkspace, pageAlignment16k, quickTest, autoBackup, verifyCrc,
        silentInstall, signV1, signV2, signV3, keyAlias,
    ).size
}
