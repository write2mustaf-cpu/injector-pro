package com.haqinpro.engine.sign

import com.android.apksig.ApkSigner
import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import java.io.File

data class SignOptions(
    val v1: Boolean = true,
    val v2: Boolean = true,
    val v3: Boolean = true,
    val minSdk: Int = 24,
)

data class SignResult(
    val output: File,
    val schemes: List<String>,
    val signerCertificateSha256: String,
)

/**
 * Signs the repackaged APK with apksig (the same library the Android build tools use),
 * so v1/v2/v3 signatures and their verifier agree with the platform.
 */
class ApkSignerWrapper {

    fun sign(
        input: File,
        output: File,
        key: SigningKey,
        options: SignOptions = SignOptions(),
    ): SignResult {
        if (!input.exists() || input.length() == 0L) {
            throw EngineException(ErrorCode.SIGN_FAILED, "ملف الإدخال غير موجود")
        }
        output.parentFile?.mkdirs()
        if (output.exists()) output.delete()

        val effective = options.copy(
            v1 = options.v1 || options.minSdk < 24,
            v3 = options.v3 && options.minSdk >= 28 || options.v3,
        )

        val signerConfig = try {
            ApkSigner.SignerConfig.Builder(
                key.alias,
                key.privateKey,
                key.certificates,
            ).build()
        } catch (error: Throwable) {
            throw EngineException.wrap(ErrorCode.SIGN_FAILED, error, "تعذر تجهيز المفتاح")
        }

        val builder = ApkSigner.Builder(listOf(signerConfig))
            .setInputApk(input)
            .setOutputApk(output)
            .setV1SigningEnabled(effective.v1)
            .setV2SigningEnabled(effective.v2)
            .setV3SigningEnabled(effective.v3)
            .setMinSdkVersion(effective.minSdk)
            .setOtherSignersSignaturesPreserved(false)
            .setCreatedBy("Haqin Pro")

        try {
            builder.build().sign()
        } catch (error: Throwable) {
            throw EngineException.wrap(ErrorCode.SIGN_FAILED, error, describe(error))
        }
        if (!output.exists() || output.length() == 0L) {
            throw EngineException(ErrorCode.SIGN_FAILED, "لم يُنتج ملف موقّع")
        }
        val schemes = buildList {
            if (effective.v1) add("v1")
            if (effective.v2) add("v2")
            if (effective.v3) add("v3")
        }
        return SignResult(output, schemes, sha256(key.certificates.first().encoded))
    }

    private fun describe(error: Throwable): String {
        val message = error.message ?: error.javaClass.simpleName
        return when {
            message.contains("password", true) -> "كلمة المرور غير صحيحة"
            message.contains("alias", true) -> "الاسم المستعار للمفتاح غير موجود"
            message.contains("expired", true) -> "الشهادة منتهية الصلاحية"
            message.contains("No signature", true) -> "تعذر إنشاء التوقيع"
            else -> message
        }
    }

    private fun sha256(bytes: ByteArray): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
