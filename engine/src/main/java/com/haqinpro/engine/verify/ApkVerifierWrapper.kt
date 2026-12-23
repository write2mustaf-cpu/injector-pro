package com.haqinpro.engine.verify

import android.content.Context
import com.android.apksig.ApkVerifier
import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.engine.axml.AndroidManifest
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
 * One thing wrong with a package's structure. [fatal] issues stop delivery; the rest are advice.
 */
data class StructureIssue(val message: String, val fatal: Boolean)

/**
 * Final gate before an APK is handed to the user: signature schemes, ZIP structure, the rules the
 * platform applies when it parses an archive (stored `resources.arsc`, page-aligned native libs,
 * safe entry names), CRC of every entry, and — when a [Context] is available — the platform's own
 * package parser.
 */
class ApkVerifierWrapper(private val context: Context? = null) {

    fun verify(
        file: File,
        minSdk: Int = 24,
        checkCrc: Boolean = true,
        targetSdk: Int? = null,
    ): VerifyReport {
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

        inspectStructure(file, targetSdk).forEach { issue ->
            if (issue.fatal) errors.add(issue.message) else warnings.add(issue.message)
        }
        platformParse(file)?.let { errors.add(it) }

        return VerifyReport(
            valid = errors.isEmpty(),
            schemes = schemes,
            errors = errors,
            warnings = warnings,
            signerSha256 = signer,
            entryCount = entryCount,
        )
    }

    /**
     * The checks Android itself relies on when it opens a package. Separated from [verify] so the
     * repair tools can ask "is this structurally sound?" without demanding a signature.
     */
    fun inspectStructure(file: File, targetSdk: Int? = null): List<StructureIssue> {
        val issues = mutableListOf<StructureIssue>()
        if (!file.exists() || file.length() == 0L) {
            return listOf(StructureIssue("الملف غير موجود أو فارغ", fatal = true))
        }
        val archive = try {
            ZipArchive.open(file)
        } catch (error: Throwable) {
            return listOf(StructureIssue("بنية ZIP غير سليمة: ${error.message}", fatal = true))
        }
        archive.use {
            val manifestEntry = archive.entry("AndroidManifest.xml")
            if (manifestEntry == null) {
                issues.add(StructureIssue("مدخل مطلوب مفقود: AndroidManifest.xml", fatal = true))
            }
            // A config split (density, ABI, language) carries no code; only a base package must.
            val isSplit = manifestEntry != null && runCatching {
                AndroidManifest.parse(archive.read(manifestEntry)).isSplit
            }.getOrDefault(false)
            val dexEntries = archive.entries.filter { isDex(it.name) }
            if (dexEntries.isEmpty() && !isSplit) {
                issues.add(StructureIssue("لا يوجد ملف dex في الحزمة", fatal = true))
            }
            dexEntries.filter { it.uncompressedSize == 0L }.forEach {
                issues.add(StructureIssue("ملف dex فارغ: ${it.name}", fatal = true))
            }
            val arsc = archive.entry("resources.arsc")
            when {
                arsc == null -> issues.add(
                    StructureIssue("لا يوجد resources.arsc — تطبيق بلا جدول موارد", fatal = false),
                )
                // Android 11+ refuses an APK whose resource table is compressed.
                !arsc.isStored -> issues.add(
                    StructureIssue("resources.arsc مضغوط (يجب أن يكون STORED)", fatal = true),
                )
                // The platform mmaps the table, so a stored one must start on a 4-byte boundary.
                arsc.dataOffset % 4L != 0L -> issues.add(
                    StructureIssue("resources.arsc غير محاذى على 4 بايت", fatal = true),
                )
            }
            archive.entries.filter { it.name.startsWith("lib/") && it.name.endsWith(".so") }
                .filter { it.dataOffset % NATIVE_PAGE != 0L }
                .forEach {
                    issues.add(
                        StructureIssue(
                            "مكتبة أصلية غير محاذاة على 4KB: ${it.name}",
                            fatal = (targetSdk ?: 0) >= 35,
                        ),
                    )
                }
            archive.entries.filter { it.name.isUnsafeEntryName() }.take(5).forEach {
                issues.add(StructureIssue("مسار غير آمن داخل الحزمة: ${it.name}", fatal = true))
            }
            if (archive.entries.any { it.isEncrypted }) {
                issues.add(StructureIssue("مدخلات مشفرة لا يمكن للنظام قراءتها", fatal = true))
            }
            if (archive.entries.isEmpty()) {
                issues.add(StructureIssue("الحزمة بلا أي مدخل", fatal = true))
            }
        }
        return issues
    }

    /** The platform's own parser; null when it accepted the package or there is nothing to ask. */
    private fun platformParse(file: File): String? {
        val manager = context?.packageManager ?: return null
        val info = try {
            @Suppress("DEPRECATION")
            manager.getPackageArchiveInfo(file.absolutePath, 0)
        } catch (error: Throwable) {
            return "تعذر على النظام قراءة الحزمة: ${error.message ?: error.javaClass.simpleName}"
        } ?: return "النظام لم يتعرف على الحزمة (getPackageArchiveInfo أعاد null)"
        if (info.packageName.isNullOrBlank()) return "الحزمة بلا اسم حزمة صالح"
        if (info.applicationInfo == null) return "الحزمة بلا ApplicationInfo"
        return null
    }

    private fun isDex(name: String): Boolean =
        name.startsWith("classes") && name.endsWith(".dex") && !name.contains('/')

    private fun String.isUnsafeEntryName(): Boolean =
        startsWith("/") || contains("\\") || split('/').any { it == ".." }

    private companion object {
        const val NATIVE_PAGE = 4096L
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
}
