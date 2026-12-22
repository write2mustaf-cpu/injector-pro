package com.haqinpro.engine.manifest

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.model.ultimate.ManifestChange
import com.haqinpro.core.model.ultimate.ManifestEdit
import com.haqinpro.engine.axml.AndroidManifest
import com.haqinpro.engine.axml.AttrIds
import com.haqinpro.engine.axml.XmlElement

/**
 * Applies a [ManifestEdit] to binary AndroidManifest.xml and reads the result back, so a change is
 * only reported when the re-parsed document really carries it.
 *
 * XML text editing is deliberately not offered: compiling text XML back to binary AXML needs aapt2,
 * which is not available on device. Every edit here is a typed operation the writer supports.
 */
class ManifestEditor {

    data class Outcome(
        val bytes: ByteArray,
        val changes: List<ManifestChange>,
        val warnings: List<String>,
    )

    fun apply(bytes: ByteArray, edit: ManifestEdit): Outcome {
        if (edit.isEmpty) {
            return Outcome(bytes, emptyList(), listOf("لا تغييرات محددة."))
        }
        val manifest = AndroidManifest.parse(bytes)
        val changes = mutableListOf<ManifestChange>()
        val warnings = mutableListOf<String>()
        val app = manifest.application

        fun flag(name: String, target: Boolean?, current: Boolean?, set: (Boolean) -> Unit) {
            if (target == null) return
            changes.add(
                ManifestChange(
                    "application android:$name",
                    current?.toString() ?: "غير محدد",
                    target.toString(),
                ),
            )
            set(target)
        }

        flag(
            "debuggable",
            edit.debuggable,
            app.android("debuggable")?.asBoolean(false),
        ) { app.setAndroidBoolean("debuggable", it) }
        flag(
            "allowBackup",
            edit.allowBackup,
            app.android("allowBackup")?.asBoolean(true),
        ) { app.setAndroidBoolean("allowBackup", it) }
        flag(
            "usesCleartextTraffic",
            edit.usesCleartextTraffic,
            app.android("usesCleartextTraffic")?.asBoolean(false),
        ) { app.setAndroidBoolean("usesCleartextTraffic", it) }
        flag(
            "largeHeap",
            edit.largeHeap,
            app.android("largeHeap")?.asBoolean(false),
        ) { app.setAndroidBoolean("largeHeap", it) }

        val legacyStorage = edit.requestLegacyExternalStorage
        if (legacyStorage != null) {
            val before = app.android("requestLegacyExternalStorage")?.asBoolean(false)
            app.setAndroidBoolean("requestLegacyExternalStorage", legacyStorage)
            changes.add(
                ManifestChange(
                    "application android:requestLegacyExternalStorage",
                    before?.toString() ?: "غير محدد",
                    legacyStorage.toString(),
                ),
            )
            if (manifest.targetSdk >= 30) {
                warnings.add(
                    "requestLegacyExternalStorage لا أثر له مع targetSdk ${manifest.targetSdk} " +
                        "(Android 11+ يتجاهله).",
                )
            }
        }
        val extractNative = edit.extractNativeLibs
        if (extractNative != null) {
            val before = manifest.extractNativeLibs
            manifest.setExtractNativeLibs(extractNative)
            changes.add(
                ManifestChange(
                    "application android:extractNativeLibs",
                    before.toString(),
                    extractNative.toString(),
                ),
            )
        }

        edit.exportedOverrides.forEach { (name, exported) ->
            val element = componentElement(manifest, name)
            if (element == null) {
                warnings.add("لا يوجد مكوّن باسم $name لتغيير exported.")
            } else {
                val before = element.android("exported")?.asBoolean(false)
                element.setAndroidBoolean("exported", exported)
                changes.add(
                    ManifestChange(
                        "$name android:exported",
                        before?.toString() ?: "غير محدد",
                        exported.toString(),
                    ),
                )
            }
        }

        edit.disabledComponents.forEach { name ->
            val element = componentElement(manifest, name)
            when {
                element == null -> warnings.add("لا يوجد مكوّن باسم $name لتعطيله.")
                isLauncher(manifest, element) -> warnings.add(
                    "المكوّن $name هو نقطة تشغيل التطبيق؛ تعطيله يمنع فتح التطبيق — لم يُغيَّر.",
                )
                else -> {
                    element.setAndroidBoolean("enabled", false)
                    changes.add(ManifestChange("$name android:enabled", "true", "false"))
                }
            }
        }

        edit.removedPermissions.forEach { permission ->
            if (permission in manifest.permissions) {
                manifest.removePermissions { it == permission }
                changes.add(ManifestChange("uses-permission $permission", "معلنة", "محذوفة"))
            } else {
                warnings.add("الصلاحية $permission غير معلنة أصلاً.")
            }
        }
        edit.addedPermissions.forEach { permission ->
            when {
                permission.isBlank() || !permission.contains('.') ->
                    warnings.add("اسم صلاحية غير صالح: $permission")
                permission in manifest.permissions -> warnings.add("الصلاحية $permission معلنة مسبقاً.")
                else -> {
                    manifest.addPermission(permission)
                    changes.add(ManifestChange("uses-permission $permission", "غير معلنة", "أُضيفت"))
                }
            }
        }

        edit.attributes.forEach { attribute ->
            if (AttrIds.of(attribute.androidName) == 0) {
                warnings.add(
                    "الخاصية android:${attribute.androidName} غير معروفة للمحرر " +
                        "(قائمة الخصائص المدعومة ثابتة) — لم تُطبَّق.",
                )
                return@forEach
            }
            val element = resolveElement(manifest, attribute.element)
            if (element == null) {
                warnings.add("لا يوجد عنصر ${attribute.element} لتعديل ${attribute.androidName}.")
                return@forEach
            }
            val before = element.android(attribute.androidName)?.asText() ?: "غير محدد"
            val value = attribute.value.trim()
            when {
                value.equals("true", true) || value.equals("false", true) ->
                    element.setAndroidBoolean(attribute.androidName, value.toBoolean())
                value.toLongOrNull() != null ->
                    element.setAndroid(attribute.androidName, value.toInt())
                else -> element.setAndroid(attribute.androidName, value)
            }
            changes.add(
                ManifestChange(
                    "${attribute.element} android:${attribute.androidName}",
                    before,
                    element.android(attribute.androidName)?.asText() ?: value,
                ),
            )
        }

        val output = manifest.toBytes()
        verify(manifest, output, edit, warnings)
        return Outcome(output, changes, warnings)
    }

    /** Preview without persisting: identical code path, bytes discarded by the caller. */
    fun preview(bytes: ByteArray, edit: ManifestEdit): Outcome = apply(bytes, edit)

    /** Structural checks the editor can make before the manifest is written. */
    fun validate(bytes: ByteArray, edit: ManifestEdit): List<String> {
        val manifest = AndroidManifest.parse(bytes)
        val issues = mutableListOf<String>()
        val launchers = manifest.activities.filter { it.isLauncher }
        if (launchers.isEmpty()) {
            issues.add("لا يوجد Activity رئيسي في هذا الملف — قد تكون قطعة split.")
        }
        if (launchers.size == 1 && launchers.first().fullName in edit.disabledComponents) {
            issues.add("لا يمكن تعطيل الـ Activity الوحيد القابل للتشغيل.")
        }
        if (edit.debuggable == true) {
            issues.add("debuggable=true يجعل التطبيق قابلاً للتنقيح — مقبول للاختبار فقط.")
        }
        if (edit.usesCleartextTraffic == true && manifest.targetSdk >= 28) {
            issues.add("السماح بـ cleartext يفتح الاتصالات غير المشفرة — استخدمه فقط عند الحاجة.")
        }
        edit.addedPermissions.forEach { permission ->
            if (permission.contains("SEND_SMS") || permission.endsWith(".SMS")) {
                issues.add("الصلاحية $permission حساسة وتحتاج موافقة المتجر والمستخدم.")
            }
        }
        return issues
    }

    fun read(bytes: ByteArray): AndroidManifest = AndroidManifest.parse(bytes)

    private fun verify(
        manifest: AndroidManifest,
        output: ByteArray,
        edit: ManifestEdit,
        warnings: MutableList<String>,
    ) {
        val reparsed = try {
            AndroidManifest.parse(output)
        } catch (error: Throwable) {
            throw EngineException(
                ErrorCode.MANIFEST_UNPARSEABLE,
                "الملف المعدّل لا يُقرأ بعد الكتابة: ${error.message}",
            )
        }
        val app = reparsed.application
        fun expect(label: String, actual: Boolean?, expected: Boolean?) {
            if (expected == null) return
            if (actual != expected) {
                throw EngineException(
                    ErrorCode.MANIFEST_UNPARSEABLE,
                    "التغيير $label لم يُكتب كما هو مطلوب (المقروء=$actual)",
                )
            }
        }
        expect("debuggable", app.android("debuggable")?.asBoolean(false), edit.debuggable)
        expect("allowBackup", app.android("allowBackup")?.asBoolean(true), edit.allowBackup)
        expect(
            "usesCleartextTraffic",
            app.android("usesCleartextTraffic")?.asBoolean(false),
            edit.usesCleartextTraffic,
        )
        expect("largeHeap", app.android("largeHeap")?.asBoolean(false), edit.largeHeap)
        expect("extractNativeLibs", reparsed.extractNativeLibs, edit.extractNativeLibs)
        edit.addedPermissions.forEach { permission ->
            if (permission !in reparsed.permissions) {
                throw EngineException(
                    ErrorCode.MANIFEST_UNPARSEABLE,
                    "الصلاحية $permission لم تُضف فعلياً",
                )
            }
        }
        edit.removedPermissions.forEach { permission ->
            if (permission in reparsed.permissions) {
                throw EngineException(
                    ErrorCode.MANIFEST_UNPARSEABLE,
                    "الصلاحية $permission لم تُحذف فعلياً",
                )
            }
        }
        if (reparsed.packageName != manifest.packageName) {
            throw EngineException(ErrorCode.MANIFEST_UNPARSEABLE, "اسم الحزمة تغيّر دون طلب")
        }
        if (warnings.isEmpty()) {
            warnings.add("تم التحقق من كل تغيير بإعادة قراءة الملف.")
        }
    }

    private fun resolveElement(manifest: AndroidManifest, path: String): XmlElement? = when {
        path == "application" -> manifest.application
        path == "manifest" -> manifest.root
        path.startsWith("application:") -> manifest.application.child(path.substringAfter(':'))
        else -> componentElement(manifest, path)
    }

    private fun componentElement(manifest: AndroidManifest, name: String): XmlElement? {
        val app = manifest.application
        val tags = listOf("activity", "activity-alias", "service", "receiver", "provider")
        return app.children.filter { it.name in tags }.firstOrNull { element ->
            val raw = element.androidText("name") ?: return@firstOrNull false
            raw == name || manifest.qualify(raw) == name
        }
    }

    private fun isLauncher(manifest: AndroidManifest, element: XmlElement): Boolean =
        manifest.activities.firstOrNull { it.element === element }?.isLauncher ?: false
}
