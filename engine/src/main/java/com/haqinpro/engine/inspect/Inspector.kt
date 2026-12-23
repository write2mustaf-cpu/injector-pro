package com.haqinpro.engine.inspect

import com.android.apksig.ApkVerifier
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.model.ultimate.CertificateInfo
import com.haqinpro.core.model.ultimate.ComponentInfo
import com.haqinpro.core.model.ultimate.CompatibilityNote
import com.haqinpro.core.model.ultimate.DexFileInfo
import com.haqinpro.core.model.ultimate.InspectorReport
import com.haqinpro.core.model.ultimate.NativeLibInfo
import com.haqinpro.core.model.ultimate.ProtectionSignal
import com.haqinpro.core.model.ultimate.SignatureReport
import com.haqinpro.core.model.ultimate.ZipEntryRow
import com.haqinpro.engine.axml.AndroidManifest
import com.haqinpro.engine.axml.XmlElement
import com.haqinpro.engine.zip.ZipArchive
import com.haqinpro.engine.zip.ZipEntryInfo
import java.io.File
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.haqinpro.engine.verify.ApkVerifierWrapper

/**
 * Structural forensic read of one package. Everything reported here is measured from the bytes of
 * the archive; nothing is inferred from the file name or from an earlier analysis.
 */
class Inspector {

    fun inspect(file: File, log: (String) -> Unit = {}): InspectorReport {
        if (!file.exists() || file.length() == 0L) {
            throw EngineException(ErrorCode.INPUT_UNREADABLE, file.name)
        }
        val started = System.currentTimeMillis()
        ZipArchive.open(file).use { archive ->
            log("فتح ${file.name} — ${archive.entries.size} مدخلاً")
            val manifestEntry = archive.entry("AndroidManifest.xml")
                ?: throw EngineException(ErrorCode.MANIFEST_MISSING, "لا يوجد AndroidManifest.xml")
            val manifest = AndroidManifest.parse(archive.read(manifestEntry))

            val dexEntries = archive.entries.filter { isDexName(it.name) }
            val dexFiles = dexEntries.map { entry -> readDex(archive, entry, log) }

            val natives = archive.entries
                .filter { it.name.startsWith("lib/") && it.name.endsWith(".so") }
                .map { entry ->
                    NativeLibInfo(
                        path = entry.name,
                        abi = entry.name.split('/').getOrNull(1) ?: "?",
                        sizeBytes = entry.uncompressedSize,
                        aligned = entry.dataOffset % 4096L == 0L,
                    )
                }

            val resourceEntries = archive.entries.filter { it.name.startsWith("res/") }
            val assetEntries = archive.entries.filter { it.name.startsWith("assets/") }
            val known = dexEntries.size + natives.size + resourceEntries.size + assetEntries.size

            val report = InspectorReport(
                sourceName = file.name,
                sizeBytes = file.length(),
                sha256 = sha256(file),
                packageName = manifest.packageName,
                versionName = manifest.versionName,
                versionCode = manifest.versionCode,
                minSdk = manifest.minSdk,
                targetSdk = manifest.targetSdk,
                compileSdk = manifest.root.androidText("compileSdkVersion")?.toIntOrNull(),
                installLocation = manifest.root.androidText("installLocation") ?: "auto",
                applicationClass = manifest.applicationClassName,
                debuggable = manifest.application.android("debuggable")?.asBoolean(false) ?: false,
                allowBackup = manifest.application.android("allowBackup")?.asBoolean(true) ?: true,
                usesCleartextTraffic = manifest.application.android("usesCleartextTraffic")
                    ?.asBoolean(false),
                extractNativeLibs = manifest.extractNativeLibs,
                isSplit = manifest.isSplit,
                splitNames = listOfNotNull(manifest.splitName),
                permissions = manifest.permissions,
                declaredPermissions = manifest.root.childrenNamed("permission")
                    .mapNotNull { it.androidText("name") },
                features = manifest.root.childrenNamed("uses-feature")
                    .mapNotNull { it.androidText("name") },
                components = components(manifest),
                dexFiles = dexFiles,
                nativeLibs = natives,
                abis = natives.map { it.abi }.distinct().sorted(),
                resourceFiles = resourceEntries.size,
                resourceBytes = resourceEntries.sumOf { it.uncompressedSize },
                assetFiles = assetEntries.size,
                assetBytes = assetEntries.sumOf { it.uncompressedSize },
                otherEntries = archive.entries.size - known,
                entries = archive.entries.map(::row),
                signatures = readSignatures(file, archive, log),
                compatibility = emptyList(),
                protections = emptyList(),
                generatedAt = started,
            )
            val complete = report.copy(
                compatibility = compatibilityOf(report, archive) + structureNotes(file, report),
                protections = protectionsOf(archive, manifest, report),
            )
            log("اكتمل الفحص في ${System.currentTimeMillis() - started}ms")
            return complete
        }
    }

    /** Plain-text report, stable enough to diff two inspections. */
    fun exportText(report: InspectorReport): String = buildString {
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(report.generatedAt))
        appendLine("تقرير فحص — حاقن برو")
        appendLine("الملف: ${report.sourceName} (${report.sizeBytes} بايت)")
        appendLine("SHA-256: ${report.sha256}")
        appendLine("التاريخ: $time")
        appendLine()
        appendLine("## الحزمة")
        appendLine("package=${report.packageName}")
        appendLine("versionName=${report.versionName} versionCode=${report.versionCode}")
        appendLine(
            "minSdk=${report.minSdk} targetSdk=${report.targetSdk} " +
                "compileSdk=${report.compileSdk ?: "-"}",
        )
        appendLine("installLocation=${report.installLocation}")
        appendLine("application=${report.applicationClass ?: "-"}")
        appendLine(
            "debuggable=${report.debuggable} allowBackup=${report.allowBackup} " +
                "cleartext=${report.usesCleartextTraffic ?: "غير محدد"} " +
                "extractNativeLibs=${report.extractNativeLibs}",
        )
        appendLine()
        appendLine("## المكونات (${report.components.size})")
        report.components.forEach {
            appendLine(
                "- [${it.kind}] ${it.name} exported=${it.exported} enabled=${it.enabled}" +
                    (if (it.isLauncher) " LAUNCHER" else "") +
                    (it.permission?.let { p -> " permission=$p" } ?: ""),
            )
        }
        appendLine()
        appendLine("## الصلاحيات (${report.permissions.size})")
        report.permissions.forEach { appendLine("- $it") }
        if (report.declaredPermissions.isNotEmpty()) {
            appendLine()
            appendLine("## صلاحيات معلنة (${report.declaredPermissions.size})")
            report.declaredPermissions.forEach { appendLine("- $it") }
        }
        appendLine()
        appendLine("## DEX (${report.dexFiles.size})")
        report.dexFiles.forEach {
            appendLine(
                "- ${it.name}: ${it.classCount} صنف، ${it.methodCount} دالة، " +
                    "${it.fieldCount} حقل، ${it.stringCount} نص، ${it.sizeBytes} بايت، " +
                    "checksum=${if (it.checksumOk) "سليم" else "تالف"}",
            )
        }
        appendLine()
        appendLine("## المكتبات الأصلية (${report.nativeLibs.size}) — ABIs: ${report.abis.joinToString()}")
        report.nativeLibs.forEach {
            appendLine("- ${it.path} (${it.sizeBytes} بايت) محاذاة 4KB=${it.aligned}")
        }
        appendLine()
        appendLine("## الموارد والأصول")
        appendLine("res: ${report.resourceFiles} ملفاً / ${report.resourceBytes} بايت")
        appendLine("assets: ${report.assetFiles} ملفاً / ${report.assetBytes} بايت")
        appendLine("مدخلات أخرى: ${report.otherEntries}")
        appendLine()
        appendLine("## التوقيع")
        appendLine(report.signatures.schemeSummary)
        report.signatures.certificates.forEach {
            appendLine("- ${it.subject} | ${it.algorithm} | ${it.sha256}")
            appendLine(
                "  صالح: ${formatDate(it.validFrom)} → ${formatDate(it.validTo)}" +
                    if (it.selfSigned) " (ذاتي التوقيع)" else "",
            )
        }
        if (report.compatibility.isNotEmpty()) {
            appendLine()
            appendLine("## ملاحظات التوافق (${report.compatibility.size})")
            report.compatibility.forEach { appendLine("- [${it.severity}] ${it.title}: ${it.detail}") }
        }
        if (report.protections.isNotEmpty()) {
            appendLine()
            appendLine("## إشارات حماية (${report.protections.size})")
            report.protections.forEach { appendLine("- ${it.name}: ${it.evidence} — ${it.impact}") }
        }
    }

    /** Case-insensitive search across the facts the report exposes. */
    fun search(report: InspectorReport, query: String): List<String> {
        val needle = query.trim()
        if (needle.isEmpty()) return emptyList()
        val hits = mutableListOf<String>()
        fun check(label: String, value: String?) {
            if (value != null && value.contains(needle, ignoreCase = true)) hits.add("$label: $value")
        }
        check("الحزمة", report.packageName)
        check("الإصدار", report.versionName)
        check("Application", report.applicationClass)
        report.permissions.forEach { check("صلاحية", it) }
        report.components.forEach {
            check("مكوّن", it.name)
            it.intentActions.forEach { action -> check("Action", action) }
        }
        report.dexFiles.forEach { check("dex", it.name) }
        report.nativeLibs.forEach { check("مكتبة", it.path) }
        report.entries.forEach { check("مدخل", it.name) }
        report.signatures.certificates.forEach { check("شهادة", it.subject) }
        report.compatibility.forEach { check("ملاحظة", "${it.title} — ${it.detail}") }
        report.protections.forEach { check("حماية", "${it.name} — ${it.evidence}") }
        return hits.distinct()
    }

    private fun readDex(archive: ZipArchive, entry: ZipEntryInfo, log: (String) -> Unit): DexFileInfo {
        val bytes = archive.read(entry)
        val headerOk = bytes.size >= 112 &&
            bytes[0] == 'd'.code.toByte() && bytes[1] == 'e'.code.toByte() &&
            bytes[2] == 'x'.code.toByte() && bytes[3] == '\n'.code.toByte()
        if (!headerOk) {
            log("${entry.name} ليس dex صالحاً")
            return DexFileInfo(entry.name, entry.uncompressedSize, 0, 0, 0, 0, checksumOk = false)
        }
        val stringIds = readU32(bytes, 56)
        val fieldIds = readU32(bytes, 80)
        val methodIds = readU32(bytes, 88)
        val classDefs = readU32(bytes, 96)
        val declaredChecksum = readU32(bytes, 8)
        val actualChecksum = java.util.zip.Adler32().apply {
            update(bytes, 12, bytes.size - 12)
        }.value
        val checksumOk = (declaredChecksum.toLong() and 0xFFFFFFFFL) == actualChecksum
        if (!checksumOk) log("${entry.name}: checksum غير مطابق")
        // A class index that parses end-to-end proves the rest of the structure is readable.
        val parses = runCatching {
            DexBackedDexFile.fromInputStream(Opcodes.getDefault(), bytes.inputStream()).classes.size
        }.getOrNull()
        if (parses == null) log("${entry.name}: تعذر تحليل الأصناف")
        return DexFileInfo(
            name = entry.name,
            sizeBytes = entry.uncompressedSize,
            classCount = classDefs,
            methodCount = methodIds,
            fieldCount = fieldIds,
            stringCount = stringIds,
            checksumOk = checksumOk && parses != null,
        )
    }

    private fun readU32(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)

    private fun readSignatures(
        file: File,
        archive: ZipArchive,
        log: (String) -> Unit,
    ): SignatureReport {
        val v1Signers = archive.entries.map { it.name }.filter {
            it.startsWith("META-INF/") &&
                (it.endsWith(".RSA") || it.endsWith(".DSA") || it.endsWith(".EC"))
        }
        var v2 = false
        var v3 = false
        var v4 = false
        val certificates = mutableListOf<CertificateInfo>()
        try {
            val result = ApkVerifier.Builder(file).build().verify()
            v2 = result.isVerifiedUsingV2Scheme
            v3 = result.isVerifiedUsingV3Scheme
            v4 = result.isVerifiedUsingV4Scheme
            result.signerCertificates.forEach { certificates.add(certificateInfo(it)) }
            result.errors.take(3).forEach { log("توقيع: $it") }
        } catch (error: Throwable) {
            log("تعذر قراءة كتلة التوقيع: ${error.message}")
        }
        val schemes = buildList {
            if (v1Signers.isNotEmpty()) add("v1")
            if (v2) add("v2")
            if (v3) add("v3")
            if (v4) add("v4")
        }
        val summary = if (schemes.isEmpty()) {
            "غير موقّع (لا v1 ولا v2/v3)"
        } else {
            "موقّع بالمخططات: ${schemes.joinToString(" + ")}"
        }
        return SignatureReport(v1Signers, v2, v3, v4, summary, certificates)
    }

    private fun components(manifest: AndroidManifest): List<ComponentInfo> {
        val app = manifest.application
        val out = mutableListOf<ComponentInfo>()
        fun add(kind: String, element: XmlElement, launcher: Boolean = false) {
            val raw = element.androidText("name") ?: return
            val actions = element.childrenNamed("intent-filter")
                .flatMap { it.childrenNamed("action") }
                .mapNotNull { it.androidText("name") }
            out.add(
                ComponentInfo(
                    kind = kind,
                    name = manifest.qualify(raw),
                    exported = element.android("exported")?.asBoolean(false) ?: false,
                    enabled = element.android("enabled")?.asBoolean(true) ?: true,
                    isLauncher = launcher,
                    intentActions = actions.distinct(),
                    permission = element.androidText("permission"),
                    process = element.androidText("process"),
                ),
            )
        }
        manifest.activities.forEach { add("activity", it.element, it.isLauncher) }
        app.childrenNamed("service").forEach { add("service", it) }
        app.childrenNamed("receiver").forEach { add("receiver", it) }
        app.childrenNamed("provider").forEach { add("provider", it) }
        return out
    }

    /**
     * The same rules the delivery gate enforces, reported up front so a package that would be
     * refused at the end is visible before any work starts.
     */
    private fun structureNotes(file: File, report: InspectorReport): List<CompatibilityNote> =
        ApkVerifierWrapper().inspectStructure(file, report.targetSdk).map { issue ->
            CompatibilityNote(
                severity = if (issue.fatal) "ERROR" else "WARNING",
                title = if (issue.fatal) "يمنع التسليم" else "ملاحظة بنيوية",
                detail = issue.message,
            )
        }

    private fun compatibilityOf(report: InspectorReport, archive: ZipArchive): List<CompatibilityNote> {
        val notes = mutableListOf<CompatibilityNote>()
        if (report.minSdk < 21) {
            notes.add(
                CompatibilityNote(
                    "WARNING",
                    "minSdk ${report.minSdk}",
                    "الأجهزة الأقدم من Android 5 لا تدعم بعض ميزات الحمولة؛ التعديل قد يفشل عليها.",
                ),
            )
        }
        if (report.targetSdk < 33) {
            notes.add(
                CompatibilityNote(
                    "INFO",
                    "targetSdk ${report.targetSdk}",
                    "التطبيق يعلن توافقاً مع Android ${report.targetSdk}؛ " +
                        "لن تُطبَّق قيود الإصدارات الأحدث عليه.",
                ),
            )
        }
        if (report.extractNativeLibs && report.nativeLibs.isNotEmpty()) {
            notes.add(
                CompatibilityNote(
                    "INFO",
                    "extractNativeLibs=true",
                    "المكتبات الأصلية تُستخرج عند التثبيت؛ الحجم على الجهاز أكبر من حجم الحزمة.",
                ),
            )
        }
        if (!report.extractNativeLibs) {
            val compressed = archive.entries
                .filter { it.name.startsWith("lib/") && it.name.endsWith(".so") }
                .filter { !it.isStored }
            if (compressed.isNotEmpty()) {
                notes.add(
                    CompatibilityNote(
                        "BLOCKER",
                        "مكتبات مضغوطة مع extractNativeLibs=false",
                        "${compressed.size} مكتبة مخزّنة مضغوطة. Android 6+ يرفض التثبيت في هذه الحالة.",
                    ),
                )
            }
        }
        val arsc = archive.entry("resources.arsc")
        if (arsc != null && !arsc.isStored) {
            notes.add(
                CompatibilityNote(
                    "BLOCKER",
                    "resources.arsc مضغوط",
                    "يجب أن يكون resources.arsc غير مضغوط (STORED) وإلا فشل التثبيت على Android 11+.",
                ),
            )
        }
        if (report.abis.isNotEmpty() && report.abis.none { it.contains("64") }) {
            notes.add(
                CompatibilityNote(
                    "WARNING",
                    "لا مكتبات 64-bit",
                    "أجهزة 64-bit فقط قد ترفض التثبيت إذا كان التطبيق يعلن دعم 64-bit في المتجر.",
                ),
            )
        }
        if (report.sizeBytes > 150L * 1024 * 1024) {
            notes.add(
                CompatibilityNote(
                    "INFO",
                    "حزمة كبيرة (${report.sizeBytes / (1024 * 1024)}MB)",
                    "المعالجة تتم بالتدفق؛ تأكد من مساحة كافية في مجلد العمل.",
                ),
            )
        }
        if (report.isSplit) {
            notes.add(
                CompatibilityNote(
                    "WARNING",
                    "حزمة مقسّمة (split=${report.splitNames.joinToString()})",
                    "هذه قطعة من حزمة مقسّمة؛ تحتاج دمج القطع قبل التعديل.",
                ),
            )
        }
        if (report.debuggable) {
            notes.add(
                CompatibilityNote(
                    "INFO",
                    "debuggable=true",
                    "التطبيق قابل للتنقيح أصلاً؛ التعديل لا يغيّر هذه الحالة.",
                ),
            )
        }
        return notes
    }

    private fun protectionsOf(
        archive: ZipArchive,
        manifest: AndroidManifest,
        report: InspectorReport,
    ): List<ProtectionSignal> {
        val signals = mutableListOf<ProtectionSignal>()
        val packerLibs = listOf(
            "libjiagu", "libshell", "libexec.so", "libDexHelper", "libmobisec", "libnesec", "libtup.so",
        )
        report.nativeLibs
            .filter { lib -> packerLibs.any { lib.path.contains(it, ignoreCase = true) } }
            .forEach {
                signals.add(
                    ProtectionSignal(
                        "مكتبة حماية معروفة",
                        it.path,
                        "قد يعيد التطبيق تشغيل dex من مكتبة أصلية؛ تعديل dex المباشر قد لا يُنفَّذ.",
                    ),
                )
            }
        archive.entries.filter { it.name.startsWith("assets/") && it.name.endsWith(".dex") }
            .forEach {
                signals.add(
                    ProtectionSignal(
                        "dex مخزّن في assets",
                        it.name,
                        "التطبيق يحمّل dex من الأصول؛ تعديل classes.dex وحده قد لا يكفي.",
                    ),
                )
            }
        val suspiciousMeta = manifest.metaDataNames().filter {
            listOf("jiagu", "packer", "protect", "secneo", "bangcle", "ijiami").any { key ->
                it.contains(key, ignoreCase = true)
            }
        }
        suspiciousMeta.forEach {
            signals.add(
                ProtectionSignal(
                    "meta-data حماية",
                    it,
                    "مؤشر على تغليف/تحقق داخلي؛ راجع سلوك التطبيق بعد التعديل.",
                ),
            )
        }
        val totalClasses = report.totalDexClasses
        if (report.dexFiles.isNotEmpty() && totalClasses in 1..50 &&
            report.sizeBytes > 5L * 1024 * 1024
        ) {
            signals.add(
                ProtectionSignal(
                    "dex صغير جداً لحجم الحزمة",
                    "$totalClasses صنفاً فقط مع ${report.sizeBytes / (1024 * 1024)}MB",
                    "الغالب أن الشيفرة الحقيقية مشفّرة أو في مكتبة أصلية.",
                ),
            )
        }
        return signals
    }

    private fun row(entry: ZipEntryInfo) = ZipEntryRow(
        name = entry.name,
        sizeBytes = entry.uncompressedSize,
        compressedBytes = entry.compressedSize,
        method = entry.method,
        stored = entry.isStored,
    )

    private fun isDexName(name: String): Boolean =
        name == "classes.dex" ||
            (name.startsWith("classes") && name.endsWith(".dex") && !name.contains('/'))

    private fun certificateInfo(certificate: X509Certificate): CertificateInfo = CertificateInfo(
        subject = certificate.subjectX500Principal.name,
        issuer = certificate.issuerX500Principal.name,
        algorithm = certificate.sigAlgName,
        validFrom = certificate.notBefore.time,
        validTo = certificate.notAfter.time,
        sha256 = MessageDigest.getInstance("SHA-256").digest(certificate.encoded)
            .joinToString("") { "%02x".format(it) },
        selfSigned = certificate.subjectX500Principal == certificate.issuerX500Principal,
    )

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(256 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun formatDate(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
}
