package com.haqinpro.engine.dex

import com.haqinpro.engine.zip.ZipArchive
import java.io.File
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

/** Where one planned hook landed in the delivered package, if at all. */
data class AuditEntry(
    val target: String,
    val dex: String?,
    val hooked: Boolean,
)

/**
 * Proof that the injection survived the whole pipeline.
 *
 * Every earlier check inspects an intermediate: the in-memory dex after patching, the manifest
 * before repacking, the signature after signing. This one reopens the **final** file, finds the
 * payload class and confirms each planned target still calls it — the only check that can catch a
 * builder that dropped the added dex or replaced the wrong one.
 */
data class InjectionAudit(
    val payloadDex: String?,
    val entries: List<AuditEntry>,
    val metaKeys: List<String>,
) {
    val missing: List<AuditEntry> get() = entries.filter { !it.hooked }
    val ok: Boolean get() = payloadDex != null && missing.isEmpty()

    fun summaryAr(): String = when {
        payloadDex == null -> "لم يُعثر على حمولة الحقن في الحزمة النهائية"
        missing.isEmpty() -> "الحقن مؤكد في ${entries.size} هدفاً داخل $payloadDex"
        else -> "الحقن مفقود في ${missing.size} من ${entries.size}: " +
            missing.joinToString("، ") { DexAnalyzer.classNameOf(it.target) }
    }
}

class InjectionAuditor {

    fun audit(
        apk: File,
        targets: Collection<String>,
        hookClass: String,
    ): InjectionAudit {
        // Callers pass either a descriptor (`Lx/y/Hook;`) or a dotted name.
        val hookDescriptor = if (hookClass.startsWith("L") && hookClass.endsWith(";")) {
            hookClass
        } else {
            DexAnalyzer.descriptorOf(hookClass)
        }
        val planned = targets.filter { it.isNotBlank() }.map(::descriptor).distinct()
        var payloadDex: String? = null
        val found = mutableMapOf<String, AuditEntry>()
        val metaKeys = mutableListOf<String>()

        ZipArchive.open(apk).use { archive ->
            val manifest = archive.entry("AndroidManifest.xml")
            if (manifest != null) {
                metaKeys.addAll(
                    runCatching {
                        com.haqinpro.engine.axml.AndroidManifest.parse(archive.read(manifest))
                            .metaData().keys
                    }.getOrDefault(emptySet()),
                )
            }
            val dexEntries = archive.entries.filter { it.name.matches(DEX_NAME) }.sortedBy { it.name }
            for (entry in dexEntries) {
                val bytes = runCatching { archive.read(entry) }.getOrNull() ?: continue
                val dex = runCatching { DexAnalyzer.openDex(bytes) }.getOrNull() ?: continue
                if (payloadDex == null && dex.classes.any { it.type == hookDescriptor }) {
                    payloadDex = entry.name
                }
                for (classDef in dex.classes) {
                    if (classDef.type !in planned) continue
                    found[classDef.type] = AuditEntry(
                        target = classDef.type,
                        dex = entry.name,
                        hooked = callsHook(classDef, hookDescriptor),
                    )
                }
            }
        }

        val entries = planned.map { target ->
            found[target] ?: AuditEntry(target = target, dex = null, hooked = false)
        }
        return InjectionAudit(payloadDex = payloadDex, entries = entries, metaKeys = metaKeys)
    }

    private fun descriptor(name: String): String =
        if (name.startsWith("L") && name.endsWith(";")) name else DexAnalyzer.descriptorOf(name)

    /** Any surviving call into the payload counts: targets differ (onCreate, menu, attach). */
    private fun callsHook(classDef: ClassDef, hookDescriptor: String): Boolean =
        classDef.methods.any { method ->
            val implementation = method.implementation ?: return@any false
            implementation.instructions.any { instruction ->
                if (instruction !is ReferenceInstruction) return@any false
                val reference = instruction.reference
                reference is MethodReference && reference.definingClass == hookDescriptor
            }
        }

    private companion object {
        val DEX_NAME = Regex("""classes\d*\.dex""")
    }
}
