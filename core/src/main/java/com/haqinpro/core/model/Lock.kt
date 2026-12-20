package com.haqinpro.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class LockMode {
    /** Asks once per process start, never again until the app is fully killed. */
    @SerialName("SESSION") SESSION,

    /** Asks every time an activity is resumed (returning from background included). */
    @SerialName("ALWAYS") ALWAYS,
}

@Serializable
enum class LockInputType {
    @SerialName("NUMERIC") NUMERIC,
    @SerialName("TEXT") TEXT,
    @SerialName("PATTERN") PATTERN,
}

/**
 * Password gate injected in front of the host activities.
 *
 * Only a salted PBKDF2 verifier is persisted; the plaintext password never leaves the
 * editor field and is never written to the project file or the target manifest.
 */
@Serializable
data class LockSpec(
    val enabled: Boolean = false,
    val mode: LockMode = LockMode.SESSION,
    val title: String = "قفل التطبيق",
    val subtitle: String = "أدخل كلمة المرور للمتابعة",
    val iconEmoji: String = "🔒",
    val inputType: LockInputType = LockInputType.NUMERIC,
    val backgroundColor: String = "#221B14",
    val textColor: String = "#FFFDF8",
    val accentColor: String = "#D9733B",
    val salt: String = "",
    val verifier: String = "",
    val iterations: Int = 120_000,
    val maxAttempts: Int = 5,
    val lockoutStepsSeconds: List<Int> = listOf(5, 30, 60),
    val exitAfterAttempts: Boolean = false,
    val biometric: Boolean = false,
    val forgotQuestion: String = "",
    val forgotAnswerSalt: String = "",
    val forgotAnswerVerifier: String = "",
    val forgotUrl: String = "",
    val errorText: String = "كلمة المرور غير صحيحة",
    val remainingTemplate: String = "المحاولات المتبقية: {n}",
) {
    val hasPassword: Boolean get() = verifier.isNotBlank() && salt.isNotBlank()

    val hasForgotAnswer: Boolean get() = forgotAnswerVerifier.isNotBlank() && forgotAnswerSalt.isNotBlank()
}

@Serializable
data class PageSpec(
    val enabled: Boolean = false,
    val title: String = "مرحباً بك",
    val message: String = "",
    val imageBase64: String = "",
    val backgroundColor: String = "#FBF6EC",
    val textColor: String = "#2B2118",
    val accentColor: String = "#D9733B",
    val buttons: List<DialogButtonSpec> = listOf(
        DialogButtonSpec("متابعة", ButtonAction.DISMISS, "", ButtonStyle.PRIMARY),
    ),
    /** Open the page automatically on launch instead of waiting for a button. */
    val openOnLaunch: Boolean = true,
)
