package com.haqinpro.engine.sign

import com.android.apksig.ApkVerifier
import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.model.ultimate.CertificateInfo
import com.haqinpro.core.model.ultimate.SignatureInspection
import com.haqinpro.engine.zip.ZipArchive
import java.io.File
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Reads what is actually signed into a package, and compares two packages by signer identity.
 * This is what makes "تعارض توقيع" predictable before an install attempt instead of after.
 */
class SignatureInspector {

    fun inspect(file: File): SignatureInspection {
        if (!file.exists() || file.length() == 0L) {
            throw EngineException(ErrorCode.INPUT_UNREADABLE, file.name)
        }
        val v1Files = ZipArchive.open(file).use { archive ->
            archive.entries.map { it.name }.filter {
                it.startsWith("META-INF/") &&
                    (it.endsWith(".RSA") || it.endsWith(".DSA") || it.endsWith(".EC"))
            }
        }
        val problems = mutableListOf<String>()
        var v2 = false
        var v3 = false
        val certificates = mutableListOf<CertificateInfo>()
        try {
            val result = ApkVerifier.Builder(file).build().verify()
            v2 = result.isVerifiedUsingV2Scheme
            v3 = result.isVerifiedUsingV3Scheme
            result.signerCertificates.forEach { certificates.add(info(it)) }
            result.errors.forEach { problems.add("خطأ توقيع: $it") }
            result.warnings.forEach { problems.add("تحذير: $it") }
        } catch (error: Throwable) {
            problems.add("تعذر قراءة كتلة التوقيع: ${error.message}")
        }
        if (v1Files.isEmpty() && !v2 && !v3) {
            problems.add("الحزمة غير موقّعة: لن تُثبَّت على أي جهاز.")
        }
        if (v1Files.isEmpty() && v2 && !v3) {
            problems.add("توقيع v2 فقط: يعمل على Android 7+ ولا يعمل على الأقدم.")
        }
        val now = System.currentTimeMillis()
        certificates.filter { it.validTo < now }.forEach {
            problems.add("الشهادة منتهية الصلاحية منذ ${date(it.validTo)}: أعد التوقيع بمفتاح ساري.")
        }
        certificates.filter { it.selfSigned && it.validTo - it.validFrom > 100L * 365 * 24 * 3600 * 1000 }
            .forEach {
                problems.add("صلاحية الشهادة أطول من 100 سنة: بعض الأدوات ترفضها، لكن Android يقبلها.")
            }
        return SignatureInspection(
            path = file.absolutePath,
            signed = v1Files.isNotEmpty() || v2 || v3,
            v1 = v1Files.isNotEmpty(),
            v2 = v2,
            v3 = v3,
            certificates = certificates,
            problems = problems,
        )
    }

    /** Signer certificate digest of the package, or null when unsigned. */
    fun signerDigest(file: File): String? = inspect(file).primary?.sha256

    /**
     * Explains what happens when [candidate] is installed over [installed]: an update is only
     * accepted when both carry the same signer certificate.
     */
    fun compare(installed: SignatureInspection, candidate: SignatureInspection): SignatureComparison {
        if (!candidate.signed) {
            return SignatureComparison(
                compatible = false,
                summaryAr = "الملف الجديد غير موقّع — وقّعه أولاً.",
            )
        }
        if (!installed.signed) {
            return SignatureComparison(
                compatible = false,
                summaryAr = "التطبيق المثبّت غير موقّع (أو تعذر قراءته) — لا يمكن الحكم على التوافق.",
            )
        }
        val same = installed.sameSignerAs(candidate)
        val summary = if (same) {
            "نفس الموقّع: التحديث سيُثبَّت فوق المثبّت دون حذف."
        } else {
            "موقّع مختلف: Android سيرفض التحديث (INSTALL_FAILED_UPDATE_INCOMPATIBLE). " +
                "الحل: احذف التطبيق الأصلي أولاً مع فقدان بياناته، أو وقّع النسخة بنفس المفتاح."
        }
        return SignatureComparison(compatible = same, summaryAr = summary)
    }

    data class SignatureComparison(val compatible: Boolean, val summaryAr: String)

    private fun info(certificate: X509Certificate): CertificateInfo = CertificateInfo(
        subject = certificate.subjectX500Principal.name,
        issuer = certificate.issuerX500Principal.name,
        algorithm = certificate.sigAlgName,
        validFrom = certificate.notBefore.time,
        validTo = certificate.notAfter.time,
        sha256 = MessageDigest.getInstance("SHA-256").digest(certificate.encoded)
            .joinToString("") { "%02x".format(it) },
        selfSigned = certificate.subjectX500Principal == certificate.issuerX500Principal,
    )

    private fun date(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
}
