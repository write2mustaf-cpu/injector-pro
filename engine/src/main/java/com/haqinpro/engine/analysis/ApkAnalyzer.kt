package com.haqinpro.engine.analysis

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.model.ActivityInfo
import com.haqinpro.core.model.ActivityKind
import com.haqinpro.core.model.AnalysisReport
import com.haqinpro.core.model.Confidence
import com.haqinpro.core.model.DexInfo
import com.haqinpro.core.model.Finding
import com.haqinpro.core.model.Severity
import com.haqinpro.engine.axml.AndroidManifest
import com.haqinpro.engine.dex.ClassIndex
import com.haqinpro.engine.dex.DexAnalyzer
import com.haqinpro.engine.dex.DexHeaders
import com.haqinpro.engine.zip.ZipArchive
import com.haqinpro.engine.zip.ZipEntryInfo
import java.io.File

data class UnpackedApk(
    val sourceApk: File,
    val manifestBytes: ByteArray,
    val manifest: AndroidManifest,
    val dexFiles: List<Pair<String, File>>,
    val entries: List<ZipEntryInfo>,
    val abis: List<String>,
    val splitNames: List<String>,
    val signatureEntries: List<String>,
    val inputSize: Long,
    val container: String,
)

/**
 * Reads an APK (or the base APK of an APKS/XAPK container) and produces the facts the
 * rest of the pipeline and the UI need, without ever trusting the archive.
 */
class ApkAnalyzer {

    fun unpack(input: File, workDir: File, log: (String) -> Unit = {}): UnpackedApk {
        if (!input.exists()) {
            throw EngineException(ErrorCode.INPUT_UNREADABLE, input.name)
        }
        workDir.mkdirs()
        val resolved = resolveContainer(input, workDir, log)
        val archive = ZipArchive.open(resolved.file)
        try {
            if (archive.duplicateNames.isNotEmpty()) {
                log("تحذير: ${archive.duplicateNames.size} مدخل مكرر سيُصلح تلقائياً")
            }
            val manifestEntry = archive.entry("AndroidManifest.xml")
                ?: throw EngineException(ErrorCode.MANIFEST_MISSING, resolved.file.name)
            val manifestBytes = archive.read(manifestEntry)
            val manifest = AndroidManifest.parse(manifestBytes)

            val dexEntries = archive.entries
                .filter { DEX_PATTERN.matches(it.name) }
                .sortedBy { it.name }
            if (dexEntries.isEmpty()) {
                throw EngineException(ErrorCode.NO_DEX, resolved.file.name)
            }
            val dexDir = File(workDir, "dex").apply { mkdirs() }
            val dexFiles = dexEntries.map { entry ->
                val target = File(dexDir, entry.name)
                target.writeBytes(archive.read(entry))
                entry.name to target
            }

            val abis = archive.entries
                .filter { it.name.startsWith("lib/") && it.name.endsWith(".so") }
                .mapNotNull { it.name.split('/').getOrNull(1) }
                .distinct()
                .sorted()

            val signatureEntries = archive.entries
                .filter { it.name.startsWith("META-INF/") && isSignatureFile(it.name) }
                .map { it.name }

            val splits = if (manifest.isSplit) listOfNotNull(manifest.splitName) else resolved.splits

            return UnpackedApk(
                sourceApk = resolved.file,
                manifestBytes = manifestBytes,
                manifest = manifest,
                dexFiles = dexFiles,
                entries = archive.entries,
                abis = abis,
                splitNames = splits,
                signatureEntries = signatureEntries,
                inputSize = resolved.file.length(),
                container = resolved.container,
            )
        } finally {
            archive.close()
        }
    }

    /**
     * Unpacks and analyses a package the user only wants to inspect. The scratch tree is removed
     * even when the package is unreadable, so a repeated diagnosis cannot fill the disk.
     */
    fun diagnose(input: File, scratchRoot: File, log: (String) -> Unit = {}): AnalysisReport {
        val scratch = File(scratchRoot, "diag-" + java.util.UUID.randomUUID()).apply { mkdirs() }
        return try {
            analyze(unpack(input, scratch, log), log)
        } finally {
            com.haqinpro.core.util.IoUtils.deleteRecursively(scratch)
        }
    }

    fun analyze(unpacked: UnpackedApk, log: (String) -> Unit = {}): AnalysisReport {
        val manifest = unpacked.manifest
        val index = DexAnalyzer.buildIndex(unpacked.dexFiles)

        val dexInfos = unpacked.dexFiles.map { (name, file) ->
            DexHeaders.info(name, file)
        }
        val totalMethods = dexInfos.sumOf { it.methodCount }

        val activities = manifest.activities.map { activity ->
            val descriptor = DexAnalyzer.descriptorOf(activity.fullName)
            val file = unpacked.dexFiles.firstOrNull { (_, dex) ->
                runCatching { DexAnalyzer.containsClass(dex, descriptor) }.getOrDefault(false)
            }
            val hasOnCreate = file != null && runCatching {
                DexAnalyzer.hasOnCreate(file.second, descriptor)
            }.getOrDefault(false)
            var kind = index.kindOf(descriptor)
            if (kind == ActivityKind.COMPONENT_ACTIVITY && file != null) {
                val compose = runCatching { DexAnalyzer.isComposeActivity(file.second, descriptor) }
                    .getOrDefault(false)
                if (compose) kind = ActivityKind.COMPOSE
            }
            val (confidence, note) = index.confidenceFor(descriptor, hasOnCreate)
            ActivityInfo(
                name = activity.fullName,
                label = null,
                isLauncher = activity.isLauncher,
                exported = activity.exported,
                kind = kind,
                hasOnCreate = hasOnCreate,
                confidence = if (file == null) Confidence.LOW else confidence,
                noteAr = if (file == null) "الشاشة غير موجودة في أي dex (قد تكون في مكتبة ديناميكية)." else note,
            )
        }

        val findings = ProtectionDetector.detect(unpacked, manifest)
            .toMutableList()

        if (totalMethods > 60000) {
            findings.add(
                Finding(
                    id = "large-multidex",
                    titleAr = "تطبيق كبير (multidex)",
                    detailAr = "يحتوي التطبيق على $totalMethods دالة موزعة على ${dexInfos.size} ملف dex.",
                    suggestionAr = "الحقن يعمل، لكن اترك مساحة تخزين أكبر؛ تتم المعالجة بالتدفق.",
                    severity = Severity.INFO,
                )
            )
        }
        if (unpacked.splitNames.isNotEmpty()) {
            findings.add(
                Finding(
                    id = "split-package",
                    titleAr = "حزمة مقسّمة",
                    detailAr = "تم اكتشاف أجزاء: ${unpacked.splitNames.take(4).joinToString()}" +
                        if (unpacked.splitNames.size > 4) " و${unpacked.splitNames.size - 4} أخرى" else "",
                    suggestionAr = "لا يمكن تعديل الحزمة المقسّمة بأمان. وحّد الأجزاء: " +
                        "bundletool build-apks --mode=universal --bundle=app.aab --output=app.apks.",
                    severity = Severity.BLOCKER,
                )
            )
        }
        if (!manifest.extractNativeLibs && unpacked.abis.isNotEmpty()) {
            findings.add(
                Finding(
                    id = "unaligned-native",
                    titleAr = "مكتبات أصلية غير مستخرجة",
                    detailAr = "extractNativeLibs=false يتطلب محاذاة 16KB للمكتبات.",
                    suggestionAr = "سيتم ضبط المحاذاة تلقائياً أثناء البناء.",
                    severity = Severity.INFO,
                )
            )
        }
        if (unpacked.signatureEntries.isEmpty()) {
            findings.add(
                Finding(
                    id = "unsigned",
                    titleAr = "الحزمة غير موقعة",
                    detailAr = "لم يتم العثور على توقيع v1 داخل META-INF.",
                    suggestionAr = "سيتم توقيع النسخة الناتجة بمفتاحك.",
                    severity = Severity.INFO,
                )
            )
        }

        val requiredSpace = (unpacked.inputSize * 3) + 64L * 1024 * 1024
        val injectionPoints = activities.filter { it.confidence != Confidence.LOW }.map { it.name }

        return AnalysisReport(
            packageName = manifest.packageName,
            versionName = manifest.versionName,
            versionCode = manifest.versionCode,
            appLabel = manifest.packageName,
            minSdk = manifest.minSdk,
            targetSdk = manifest.targetSdk,
            applicationClass = manifest.applicationClassName,
            applicationHasOnCreate = manifest.applicationClassName?.let { app ->
                val descriptor = DexAnalyzer.descriptorOf(app)
                unpacked.dexFiles.any { (_, file) ->
                    runCatching { DexAnalyzer.hasOnCreate(file, descriptor) }.getOrDefault(false)
                }
            } ?: false,
            dexFiles = dexInfos,
            abis = unpacked.abis,
            permissions = manifest.permissions,
            activities = activities,
            services = manifest.services,
            receivers = manifest.receivers,
            providers = manifest.providers,
            isSplit = unpacked.splitNames.isNotEmpty(),
            splitNames = unpacked.splitNames,
            hasNativeLibs = unpacked.abis.isNotEmpty(),
            extractNativeLibs = manifest.extractNativeLibs,
            signedSchemes = if (unpacked.signatureEntries.isEmpty()) emptyList() else listOf("v1"),
            findings = findings,
            requiredSpaceBytes = requiredSpace,
            inputSizeBytes = unpacked.inputSize,
            totalMethods = totalMethods,
            injectionPoints = injectionPoints,
        ).also { log("اكتمل التحليل: ${activities.size} شاشة، $totalMethods دالة") }
    }

    private data class Resolved(val file: File, val container: String, val splits: List<String>)

    /**
     * Decides whether [input] is an APK or a container of APKs. The decision is made from the
     * archive layout, never from the file name alone: a renamed `.apks` must still work, and a
     * plain APK saved with an odd extension must not be rejected.
     */
    private fun resolveContainer(input: File, workDir: File, log: (String) -> Unit): Resolved {
        val extension = input.extension.lowercase()
        if (extension == "aab") {
            throw EngineException(
                ErrorCode.INPUT_NOT_APK,
                "ملفات AAB تحتاج تحويلاً مسبقاً (bundletool). صدّر APKS من المتجر ثم أعد المحاولة."
            )
        }
        ZipArchive.open(input).use { archive ->
            if (archive.contains("AndroidManifest.xml")) {
                return Resolved(input, "APK", emptyList())
            }
            val apkEntries = archive.entries.filter { it.name.endsWith(".apk") }
            if (apkEntries.isEmpty()) {
                throw EngineException(
                    ErrorCode.INPUT_NOT_APK,
                    "لا يوجد AndroidManifest.xml ولا APK داخل الملف؛ تأكد أنه حزمة أندرويد سليمة."
                )
            }
            val base = apkEntries.firstOrNull { it.name == "base.apk" }
                ?: apkEntries.firstOrNull { it.name.contains("base-") }
                ?: apkEntries.firstOrNull { !it.name.contains("config.") }
                ?: apkEntries.first()
            val target = File(workDir, "base.apk")
            archive.openEntry(base).use { inputStream ->
                target.outputStream().use { output -> inputStream.copyTo(output, 128 * 1024) }
            }
            val splits = apkEntries.filter { it != base }.map { it.name }
            log("تم استخراج ${base.name} من حزمة ${input.name} (${splits.size} جزء إضافي)")
            return Resolved(target, if (extension == "xapk") "XAPK" else "APKS", splits)
        }
    }

    private fun isSignatureFile(name: String): Boolean {
        val upper = name.uppercase()
        return upper.endsWith(".SF") || upper.endsWith(".RSA") || upper.endsWith(".DSA") ||
            upper.endsWith(".EC") || upper == "META-INF/MANIFEST.MF"
    }

    companion object {
        private val DEX_PATTERN = Regex("classes[0-9]*\\.dex")
    }
}
