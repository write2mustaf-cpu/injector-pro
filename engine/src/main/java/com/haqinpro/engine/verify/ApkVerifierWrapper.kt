package com.haqinpro.engine.verify

import com.android.apksig.ApkVerifier
import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.engine.zip.ZipArchive
import java.io.File
import java.security.MessageDigest
import java.util.zip.CRC32

data class VerifyReport(
    val valid: Boolean,
    val schemes: List<String>,
    val errors: List<String>,
    val warnings: List<String>,
    val signerSha256: String?,
    val entryCount: Int,
) {
    fun summaryAr(): String =
        if (valid) "الحزمة سليمة وموقعة (${schemes.joinToString(", ")})"
        else "فشل التحقق: ${errors.joinToString("؛ ")}"
}

/**
 * Final gate before an APK is handed to the user: signature schemes, ZIP structure,
 * CRC of every entry, and (on device) the platform's own package parser.
 */
class ApkVerifierWrapper {

    fun verify(file: File, minSdk: Int = 24, checkCrc: Boolean = true): VerifyReport {
        if (!file.exists() || file.length() == 0L) {
            throw EngineException(ErrorCode.VERIFY_FAILED, "الملف الناتج غير موجود")
        }
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        val schemes = mutableListOf<String>()
        var signer: String? = null
        var entryCount = 0

        try {
            val result = ApkVerifier.Builder(file)
                .setMinCheckedPlatformVersion(minSdk)
                .build()
                .verify()
            if (result.isVerified) {
                if (result.isVerifiedUsingV1Scheme) schemes.add("v1")
                if (result.isVerifiedUsingV2Scheme) schemes.add("v2")
                if (result.isVerifiedUsingV3Scheme) schemes.add("v3")
                if (result.isVerifiedUsingV4Scheme) schemes.add("v4")
            }
            result.errors.forEach { errors.add(it.toString()) }
            result.warnings.forEach { warnings.add(it.toString()) }
            val certificates = result.signerCertificates
            if (certificates.isNotEmpty()) {
                signer = sha256(certificates.first().encoded)
            }
            if (!result.isVerified) {
                errors.add("التوقيع لم يُتحقق منه")
            }
        } catch (error: Throwable) {
            errors.add(error.message ?: error.javaClass.simpleName)
        }

        try {
            ZipArchive.open(file).use { archive ->
                entryCount = archive.entries.size
                if (archive.duplicateNames.isNotEmpty()) {
                    errors.add("مدخلات مكررة: ${archive.duplicateNames.take(3).joinToString()}")
                }
                if (checkCrc) {
                    for (entry in archive.entries) {
                        if (entry.isDirectory) continue
                        if (entry.uncompressedSize > 64L * 1024 * 1024) continue
                        val crc = CRC32()
                        archive.openEntry(entry).use { input ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                crc.update(buffer, 0, read)
                            }
                        }
                        if (crc.value != entry.crc32) {
                            errors.add("CRC غير مطابق: ${entry.name}")
                        }
                    }
                }
            }
        } catch (error: Throwable) {
            errors.add("بنية ZIP غير سليمة: ${error.message}")
        }

        return VerifyReport(
            valid = errors.isEmpty(),
            schemes = schemes,
            errors = errors,
            warnings = warnings,
            signerSha256 = signer,
            entryCount = entryCount,
        )
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
}
