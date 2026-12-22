package com.haqinpro.engine.clone

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.model.ultimate.CloneSpec
import com.haqinpro.core.model.ultimate.ManifestChange
import com.haqinpro.engine.arsc.ArscReader
import com.haqinpro.engine.axml.AndroidManifest
import com.haqinpro.engine.axml.AttrValue
import com.haqinpro.engine.pipeline.ApkBuilder
import com.haqinpro.engine.pipeline.RepackRequest
import com.haqinpro.engine.sign.ApkSignerWrapper
import com.haqinpro.engine.sign.SigningKey
import com.haqinpro.engine.verify.ApkVerifierWrapper
import com.haqinpro.engine.verify.VerifyReport
import com.haqinpro.engine.zip.ZipArchive
import java.io.File
import java.security.MessageDigest

/**
 * Produces an independent copy of an application.
 *
 * Scope, stated plainly: install identity comes from the manifest package, so the copy is a real
 * separate app after the package rename. Class descriptors keep their original names — that is
 * legal and does not need rewriting — but every manifest value that mentioned the old package
 * (provider authorities, custom permissions, target components) is rewritten so the copy does not
 * collide with the original. Resources keep their ids; the launcher icon is changed by overwriting
 * the bitmaps the existing icon id points at, because creating new resource ids needs aapt2.
 */
class Cloner(
    private val builder: ApkBuilder = ApkBuilder(),
    private val signer: ApkSignerWrapper = ApkSignerWrapper(),
    private val verifier: ApkVerifierWrapper = ApkVerifierWrapper(),
) {

    data class Result(
        val output: File,
        val packageName: String,
        val changes: List<ManifestChange>,
        val warnings: List<String>,
        val iconFiles: List<String>,
        val verify: VerifyReport,
        val sha256: String,
        val bytes: Long,
    )

    fun clone(
        input: File,
        output: File,
        spec: CloneSpec,
        key: SigningKey,
        log: (String) -> Unit = {},
    ): Result {
        if (!input.exists()) throw EngineException(ErrorCode.INPUT_UNREADABLE, input.name)
        ZipArchive.open(input).use { archive ->
            val manifestEntry = archive.entry("AndroidManifest.xml")
                ?: throw EngineException(ErrorCode.MANIFEST_MISSING, "لا يوجد AndroidManifest.xml")
            val originalBytes = archive.read(manifestEntry)
            val manifest = AndroidManifest.parse(originalBytes)
            val issues = spec.issues(manifest.packageName)
            if (issues.isNotEmpty()) {
                throw EngineException(ErrorCode.CLONE_FAILED, issues.joinToString(" | "))
            }

            val changes = mutableListOf<ManifestChange>()
            val warnings = mutableListOf<String>()
            val oldPackage = manifest.packageName

            changes.add(ManifestChange("manifest package", oldPackage, spec.packageName))
            manifest.root.setPlain("package", spec.packageName)

            spec.versionCode?.let { code ->
                val before = manifest.versionCode
                manifest.root.setAndroid("versionCode", code.toInt())
                changes.add(ManifestChange("android:versionCode", before.toString(), code.toString()))
            }
            spec.versionName?.let { name ->
                val before = manifest.versionName
                manifest.root.setAndroid("versionName", name)
                changes.add(ManifestChange("android:versionName", before, name))
            }
            if (spec.minSdk != null || spec.targetSdk != null) {
                val usesSdk = manifest.root.child("uses-sdk")
                    ?: com.haqinpro.engine.axml.XmlElement("uses-sdk").also { manifest.root.addChild(it) }
                spec.minSdk?.let { value ->
                    val before = manifest.minSdk
                    usesSdk.setAndroid("minSdkVersion", value)
                    changes.add(ManifestChange("uses-sdk minSdkVersion", before.toString(), value.toString()))
                }
                spec.targetSdk?.let { value ->
                    val before = manifest.targetSdk
                    usesSdk.setAndroid("targetSdkVersion", value)
                    changes.add(
                        ManifestChange("uses-sdk targetSdkVersion", before.toString(), value.toString()),
                    )
                }
            }
            spec.installLocation?.let { location ->
                val before = manifest.root.androidText("installLocation") ?: "auto"
                manifest.root.setAndroid("installLocation", location.manifestValue)
                changes.add(ManifestChange("android:installLocation", before, location.manifestValue))
            }
            spec.appLabel?.let { label ->
                val before = manifest.application.androidText("label") ?: ""
                manifest.application.setAndroid("label", label)
                changes.add(ManifestChange("application android:label", before, label))
            }
            spec.debuggable?.let { value ->
                val before = manifest.application.android("debuggable")?.asBoolean(false)
                manifest.application.setAndroidBoolean("debuggable", value)
                changes.add(ManifestChange("android:debuggable", before.toString(), value.toString()))
            }
            spec.allowBackup?.let { value ->
                val before = manifest.application.android("allowBackup")?.asBoolean(true)
                manifest.application.setAndroidBoolean("allowBackup", value)
                changes.add(ManifestChange("android:allowBackup", before.toString(), value.toString()))
            }

            // Rewrite every textual mention of the old package so authorities and custom
            // permissions of the copy cannot clash with the original.
            val rewritten = rewritePackageMentions(manifest, oldPackage, spec.packageName)
            if (rewritten > 0) {
                changes.add(
                    ManifestChange(
                        "مراجع اسم الحزمة داخل الـ manifest",
                        oldPackage,
                        "${spec.packageName} ($rewritten موضعاً)",
                    ),
                )
            }

            val replacements = mutableMapOf("AndroidManifest.xml" to manifest.toBytes())
            val iconPng = spec.iconPng
            val iconFiles = if (iconPng != null) {
                replaceIcon(archive, manifest, iconPng, replacements, warnings, log)
            } else {
                emptyList()
            }

            output.parentFile?.mkdirs()
            if (output.exists()) output.delete()
            builder.build(
                RepackRequest(
                    input = input,
                    output = output,
                    replacements = replacements,
                    stripSignatures = true,
                ),
            )
            log("أُعيد تجميع ${output.name} (${output.length()} بايت)")

            val signedFile = File(output.parentFile, output.name + ".signed")
            if (signedFile.exists()) signedFile.delete()
            val signed = signer.sign(
                input = output,
                output = signedFile,
                key = key,
                options = com.haqinpro.engine.sign.SignOptions(
                    v1 = manifest.minSdk < 24,
                    v2 = true,
                    v3 = true,
                    minSdk = manifest.minSdk,
                ),
            )
            log("وُقّعت النسخة: ${signed.schemes.joinToString("+")}")
            if (output.exists()) output.delete()
            if (!signedFile.renameTo(output)) {
                signedFile.copyTo(output, overwrite = true)
                signedFile.delete()
            }

            val verify = verifier.verify(output, minSdk = manifest.minSdk)
            if (!verify.valid) {
                throw EngineException(ErrorCode.VERIFY_FAILED, verify.errors.joinToString("؛ "))
            }

            // Identity check: read the copy back and confirm what the device will see.
            ZipArchive.open(output).use { copy ->
                val copyManifest = copy.entry("AndroidManifest.xml")
                    ?: throw EngineException(ErrorCode.MANIFEST_MISSING, "النسخة بلا manifest")
                val parsed = AndroidManifest.parse(copy.read(copyManifest))
                if (parsed.packageName != spec.packageName) {
                    throw EngineException(
                        ErrorCode.CLONE_FAILED,
                        "اسم الحزمة في النسخة (${parsed.packageName}) لا يطابق المطلوب",
                    )
                }
                if (spec.versionCode != null && parsed.versionCode != spec.versionCode) {
                    throw EngineException(ErrorCode.CLONE_FAILED, "versionCode لم يُكتب كما هو مطلوب")
                }
                if (iconPng != null && iconFiles.isEmpty()) {
                    warnings.add("لم تُستبدل أي أيقونة: قد تكون أيقونة تكيّفية (XML) بلا صور نقطية.")
                }
            }

            return Result(
                output = output,
                packageName = spec.packageName,
                changes = changes,
                warnings = warnings,
                iconFiles = iconFiles,
                verify = verify,
                sha256 = sha256(output),
                bytes = output.length(),
            )
        }
    }

    /** Problems the user must know before cloning. */
    fun conflicts(spec: CloneSpec, installedPackages: Set<String>): List<String> = buildList {
        if (spec.packageName in installedPackages) {
            add("الحزمة ${spec.packageName} مثبّتة بالفعل — ستحتاج حذفها أو اختيار اسم آخر.")
        }
        if (spec.packageName.startsWith("android.") || spec.packageName.startsWith("com.android.")) {
            add("بادئة اسم الحزمة محجوزة للنظام — اختر بادئة أخرى.")
        }
        if (spec.packageName.split('.').any { it.equals("test", true) || it.equals("example", true) }) {
            add("أسماء مثل example/test قد تُرفض من بعض المتاجر (ليست مشكلة للتثبيت المحلي).")
        }
    }

    private fun replaceIcon(
        archive: ZipArchive,
        manifest: AndroidManifest,
        png: ByteArray,
        replacements: MutableMap<String, ByteArray>,
        warnings: MutableList<String>,
        log: (String) -> Unit,
    ): List<String> {
        val iconValue = manifest.application.android("icon")
        val iconId = when (iconValue) {
            is AttrValue.Reference -> iconValue.id
            is AttrValue.IntValue -> iconValue.data
            else -> null
        }
        if (iconId == null) {
            warnings.add("لا يوجد android:icon في الـ manifest — لم تُغيَّر أيقونة.")
            return emptyList()
        }
        val arscEntry = archive.entry("resources.arsc")
        if (arscEntry == null) {
            warnings.add("لا يوجد resources.arsc — لا يمكن تحديد ملفات الأيقونة.")
            return emptyList()
        }
        val resolved = try {
            ArscReader.parse(archive.read(arscEntry)).filesFor(iconId)
        } catch (error: Throwable) {
            log("تعذر قراءة جدول الموارد: ${error.message}")
            throw EngineException(
                ErrorCode.RESOURCE_PARSE_FAILED,
                error.message ?: "resources.arsc غير قابل للقراءة",
            )
        }
        val raster = resolved.filter {
            val lower = it.path.lowercase()
            lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".jpg")
        }
        val xml = resolved.filter { it.path.lowercase().endsWith(".xml") }
        if (xml.isNotEmpty() && raster.isEmpty()) {
            warnings.add(
                "الأيقونة تكيّفية (${xml.size} ملف XML) بلا صور نقطية؛ " +
                    "لا يمكن استبدالها دون aapt2 — ستبقى أيقونة الأصل.",
            )
        }
        raster.forEach { file ->
            if (archive.contains(file.path)) {
                replacements[file.path] = png
                log("أيقونة: استُبدل ${file.path} (${file.configKey})")
            }
        }
        return raster.map { it.path }.distinct()
    }

    private fun rewritePackageMentions(
        manifest: AndroidManifest,
        oldPackage: String,
        newPackage: String,
    ): Int {
        var count = 0
        fun walk(element: com.haqinpro.engine.axml.XmlElement) {
            element.attributes.forEach { attribute ->
                val value = attribute.value
                if (value is AttrValue.Text && value.value.contains(oldPackage)) {
                    attribute.value = AttrValue.Text(value.value.replace(oldPackage, newPackage))
                    count++
                }
            }
            element.children.forEach(::walk)
        }
        walk(manifest.root)
        // Authorities are frequently written as "${applicationId}.fileprovider" in source but end
        // up as a literal here; the pass above already covers the literal form.
        return count
    }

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
}
